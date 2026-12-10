package com.notnamedfrank.iptv

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.notnamedfrank.iptv.data.Account
import com.notnamedfrank.iptv.data.Category
import com.notnamedfrank.iptv.data.Channel
import com.notnamedfrank.iptv.data.Prefs
import com.notnamedfrank.iptv.data.Programme
import com.notnamedfrank.iptv.data.Repository
import com.notnamedfrank.iptv.data.XtreamClient
import com.notnamedfrank.iptv.player.PlayerFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

enum class Screen { Login, Guide, Player }

const val CAT_ALL = "__all"
const val CAT_FAV = "__fav"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", prefs.userAgent).build())
        }
        .build()
    private val api = XtreamClient(http)
    private val repo = Repository(app, api)

    var account by mutableStateOf(prefs.account); private set
    var screen by mutableStateOf(if (account != null) Screen.Guide else Screen.Login); private set

    var categories by mutableStateOf<List<Category>>(emptyList()); private set
    var channels by mutableStateOf<List<Channel>>(emptyList()); private set
    var epg by mutableStateOf<Map<String, List<Programme>>>(emptyMap()); private set
    var favorites by mutableStateOf(prefs.favorites); private set
    var streamFormat by mutableStateOf(prefs.streamFormat); private set

    var selectedCategory by mutableStateOf(prefs.lastCategory ?: CAT_ALL); private set
    var search by mutableStateOf("")

    var status by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var loginBusy by mutableStateOf(false); private set

    // --- Player state
    var nowPlaying by mutableStateOf<Channel?>(null); private set
    var isBuffering by mutableStateOf(false); private set
    var playerMessage by mutableStateOf<String?>(null); private set
    private var zapList: List<Channel> = emptyList()
    private var player: ExoPlayer? = null
    private var retryJob: Job? = null
    private var retryCount = 0
    private var loadJob: Job? = null

    val visibleChannels: List<Channel> by derivedStateOf {
        val q = search.trim()
        when {
            q.isNotEmpty() -> channels.filter { it.name.contains(q, ignoreCase = true) }
            selectedCategory == CAT_ALL -> channels
            selectedCategory == CAT_FAV -> channels.filter { it.streamId in favorites }
            else -> channels.filter { it.categoryId == selectedCategory }
        }
    }

    val categoryTitle: String by derivedStateOf {
        when (selectedCategory) {
            CAT_ALL -> "All channels"
            CAT_FAV -> "Favourites"
            else -> categories.firstOrNull { it.id == selectedCategory }?.name ?: "All channels"
        }
    }

    init {
        if (account != null) load(force = false)
    }

    // ---------------------------------------------------------------- Account

    fun login(serverInput: String, userInput: String, passInput: String) {
        if (loginBusy) return
        var user = userInput.trim()
        var pass = passInput
        if (user.isEmpty() || pass.isEmpty()) {
            XtreamClient.credentialsFromLink(serverInput)?.let { (u, p) -> user = u; pass = p }
        }
        if (serverInput.isBlank() || user.isEmpty() || pass.isEmpty()) {
            error = "Please fill in the server, username and password."
            return
        }
        val acc = Account(XtreamClient.normalizeServer(serverInput), user, pass)
        loginBusy = true
        error = null
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { api.login(acc) }
                repo.clear()
                prefs.account = acc
                account = acc
                channels = emptyList()
                epg = emptyMap()
                screen = Screen.Guide
                load(force = true)
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                loginBusy = false
            }
        }
    }

    fun logout() {
        stopPlayback()
        loadJob?.cancel()
        prefs.account = null
        repo.clear()
        account = null
        channels = emptyList()
        categories = emptyList()
        epg = emptyMap()
        status = null
        error = null
        screen = Screen.Login
    }

    // ---------------------------------------------------------------- Loading

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        val acc = account ?: return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            error = null
            try {
                if (channels.isEmpty()) {
                    repo.loadCached()?.let { (c, ch) -> categories = c; channels = ch }
                }
                if (force || channels.isEmpty() || repo.channelsStale()) {
                    status = "Updating channels…"
                    try {
                        val (c, ch) = repo.refreshChannels(acc)
                        categories = c
                        channels = ch
                    } catch (e: Exception) {
                        if (channels.isEmpty()) error = "Couldn't load channels: ${friendly(e)}"
                    }
                }
                if (selectedCategory != CAT_ALL && selectedCategory != CAT_FAV &&
                    categories.none { it.id == selectedCategory }
                ) selectCategory(CAT_ALL)

                if (channels.isNotEmpty()) {
                    if (epg.isEmpty()) {
                        status = "Loading guide…"
                        epg = repo.loadEpg(channels)
                    }
                    status = "Updating guide…"
                    val downloaded = runCatching { repo.ensureEpg(acc, force) }.getOrDefault(false)
                    if (downloaded) {
                        val fresh = repo.loadEpg(channels)
                        if (fresh.isNotEmpty() || epg.isEmpty()) epg = fresh
                    }
                }
            } finally {
                status = null
            }
        }
    }

    // ---------------------------------------------------------------- Guide

    fun selectCategory(id: String) {
        selectedCategory = id
        search = ""
        prefs.lastCategory = id
    }

    fun toggleFavorite(ch: Channel) {
        favorites = if (ch.streamId in favorites) favorites - ch.streamId else favorites + ch.streamId
        prefs.favorites = favorites
    }

    fun setFormat(format: String) {
        streamFormat = format
        prefs.streamFormat = format
    }

    fun schedule(ch: Channel): List<Programme> = ch.epgId?.let { epg[it] } ?: emptyList()

    /** The programme on now and the one after it. */
    fun nowNext(ch: Channel, now: Long): Pair<Programme?, Programme?> {
        val list = schedule(ch)
        val i = list.indexOfFirst { it.end > now }
        if (i < 0) return null to null
        val first = list[i]
        return if (first.start <= now) first to list.getOrNull(i + 1) else null to first
    }

    // ---------------------------------------------------------------- Playback

    fun obtainPlayer(): ExoPlayer = player ?: PlayerFactory.create(getApplication(), http).also { p ->
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                when (state) {
                    Player.STATE_READY -> {
                        retryCount = 0
                        playerMessage = null
                    }
                    // A live stream should never "end" – the connection dropped. Reconnect.
                    Player.STATE_ENDED -> scheduleReconnect(null)
                    else -> Unit
                }
            }

            override fun onPlayerError(e: PlaybackException) {
                if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    p.seekToDefaultPosition()
                    p.prepare()
                } else {
                    scheduleReconnect(e)
                }
            }
        })
        player = p
    }

    fun play(ch: Channel, list: List<Channel>) {
        zapList = list.ifEmpty { listOf(ch) }
        nowPlaying = ch
        screen = Screen.Player
        startStream()
    }

    /** Next (+1) / previous (-1) channel in the list you opened it from. */
    fun zap(delta: Int) {
        val list = zapList
        if (list.isEmpty()) return
        val i = list.indexOfFirst { it.streamId == nowPlaying?.streamId }
        val next = if (i < 0) list.first() else list[((i + delta) % list.size + list.size) % list.size]
        nowPlaying = next
        startStream()
    }

    fun closePlayer() {
        stopPlayback()
        screen = Screen.Guide
    }

    fun onAppBackground() {
        retryJob?.cancel()
        player?.stop()
    }

    fun onAppForeground() {
        if (screen == Screen.Player) startStream()
    }

    private fun startStream() {
        retryCount = 0
        playerMessage = null
        tune()
    }

    private fun tune() {
        val ch = nowPlaying ?: return
        val acc = account ?: return
        retryJob?.cancel()
        val p = obtainPlayer()
        p.setMediaItem(PlayerFactory.mediaItem(api.streamUrl(acc, ch, streamFormat)))
        p.prepare()
        p.playWhenReady = true
    }

    private fun scheduleReconnect(e: PlaybackException?) {
        if (screen != Screen.Player) return
        retryJob?.cancel()
        retryCount++
        val wait = (retryCount * 1000L).coerceAtMost(8000L)
        playerMessage = buildString {
            append("Reconnecting…")
            if (retryCount > 3 && e != null) append("\n(${e.errorCodeName})")
            if (retryCount > 6 && streamFormat == "ts") append("\nTip: try HLS in the menu")
        }
        retryJob = viewModelScope.launch {
            delay(wait)
            if (screen == Screen.Player) tune()
        }
    }

    private fun stopPlayback() {
        retryJob?.cancel()
        player?.stop()
        player?.clearMediaItems()
        isBuffering = false
        playerMessage = null
    }

    override fun onCleared() {
        player?.release()
        player = null
    }

    private fun friendly(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> "Can't find that server. Check the address and your internet."
        is java.net.SocketTimeoutException -> "The server took too long to answer."
        is java.net.ConnectException -> "Couldn't connect to the server."
        else -> e.message ?: e.javaClass.simpleName
    }
}
