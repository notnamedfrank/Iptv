package com.notnamedfrank.iptv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Caches channel lists and the guide on disk so the app opens instantly and refreshes once a day. */
class Repository(context: Context, private val api: XtreamClient) {
    private val dir = context.filesDir
    private val categoriesFile = File(dir, "categories.json")
    private val channelsFile = File(dir, "channels.json")
    private val epgFile = File(dir, "epg.xml")

    fun clear() {
        listOf(categoriesFile, channelsFile, epgFile).forEach { it.delete() }
    }

    fun channelsStale() = isStale(channelsFile)

    suspend fun loadCached(): Pair<List<Category>, List<Channel>>? = withContext(Dispatchers.IO) {
        if (!channelsFile.exists()) return@withContext null
        runCatching {
            val cats = if (categoriesFile.exists()) XtreamClient.parseCategories(categoriesFile.readText()) else emptyList()
            cats to XtreamClient.parseChannels(channelsFile.readText())
        }.getOrNull()
    }

    suspend fun refreshChannels(acc: Account): Pair<List<Category>, List<Channel>> = withContext(Dispatchers.IO) {
        val catsJson = runCatching { api.fetchCategoriesJson(acc) }.getOrDefault("[]")
        val chJson = api.fetchChannelsJson(acc)
        val cats = XtreamClient.parseCategories(catsJson)
        val chs = XtreamClient.parseChannels(chJson)
        writeAtomically(categoriesFile, catsJson)
        writeAtomically(channelsFile, chJson)
        cats to chs
    }

    /** Downloads the guide if we don't have one or it's more than a day old. Keeps the old one on failure. */
    suspend fun ensureEpg(acc: Account, force: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!force && !isStale(epgFile)) return@withContext false
        val tmp = File(dir, "epg.tmp")
        try {
            api.downloadEpg(acc, tmp)
            tmp.length() > 100 && tmp.renameTo(epgFile)
        } finally {
            tmp.delete()
        }
    }

    suspend fun loadEpg(channels: List<Channel>): Map<String, List<Programme>> = withContext(Dispatchers.Default) {
        if (!epgFile.exists()) return@withContext emptyMap()
        val wanted = channels.mapNotNullTo(HashSet()) { it.epgId }
        val now = System.currentTimeMillis()
        XmltvParser.parse(epgFile, wanted, now - 3 * HOUR, now + 48 * HOUR)
    }

    private fun isStale(f: File) = !f.exists() || System.currentTimeMillis() - f.lastModified() > 20 * HOUR

    private fun writeAtomically(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        tmp.renameTo(f)
    }

    companion object {
        const val HOUR = 60 * 60 * 1000L
    }
}
