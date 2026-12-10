package com.notnamedfrank.iptv.data

import android.net.Uri
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException

/** Talks to an "Xtream Codes" style IPTV panel (server + username + password). */
class XtreamClient(private val http: OkHttpClient) {

    private fun api(acc: Account, action: String?): HttpUrl =
        "${acc.server}/player_api.php".toHttpUrl().newBuilder()
            .addQueryParameter("username", acc.username)
            .addQueryParameter("password", acc.password)
            .apply { if (action != null) addQueryParameter("action", action) }
            .build()

    private fun get(url: HttpUrl): String {
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                if (resp.code == 401 || resp.code == 403) throw IOException("Wrong username or password (HTTP ${resp.code})")
                throw IOException("Server returned HTTP ${resp.code}")
            }
            return resp.body?.string() ?: throw IOException("Empty response from server")
        }
    }

    /** Throws with a readable message if the login is not valid. */
    fun login(acc: Account) {
        val body = get(api(acc, null))
        val json = JSONTokener(body).nextValue() as? JSONObject
            ?: throw IOException("Wrong username or password")
        val info = json.optJSONObject("user_info") ?: throw IOException("This doesn't look like an Xtream Codes server")
        if (info.optInt("auth", 0) != 1) throw IOException("Wrong username or password")
        val status = info.str("status")
        if (status != null && !status.equals("Active", ignoreCase = true)) {
            throw IOException("Account status: $status")
        }
    }

    fun fetchCategoriesJson(acc: Account): String = get(api(acc, "get_live_categories"))
    fun fetchChannelsJson(acc: Account): String = get(api(acc, "get_live_streams"))

    fun downloadEpg(acc: Account, dest: File) {
        val url = "${acc.server}/xmltv.php".toHttpUrl().newBuilder()
            .addQueryParameter("username", acc.username)
            .addQueryParameter("password", acc.password)
            .build()
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Guide download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IOException("Empty guide")
            dest.outputStream().use { out -> body.byteStream().copyTo(out, 64 * 1024) }
        }
    }

    fun streamUrl(acc: Account, ch: Channel, format: String): String =
        "${acc.server}/live/${Uri.encode(acc.username)}/${Uri.encode(acc.password)}/${ch.streamId}.$format"

    companion object {
        /** Accepts "tv.example.com", "http://tv.example.com:8080/", or a pasted player_api / get.php link. */
        fun normalizeServer(input: String): String {
            var s = input.trim()
            if (!s.contains("://")) s = "http://$s"
            val url = s.toHttpUrlOrNull() ?: return s.trimEnd('/')
            val path = url.encodedPath.trimEnd('/')
                .removeSuffix("/player_api.php").removeSuffix("/get.php").removeSuffix("/xmltv.php")
            val port = if (url.port == HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
            return "${url.scheme}://${url.host}$port$path".trimEnd('/')
        }

        /** If a full M3U/API link with username & password was pasted into the server box, pull them out. */
        fun credentialsFromLink(input: String): Pair<String, String>? {
            val url = input.trim().toHttpUrlOrNull() ?: return null
            val u = url.queryParameter("username") ?: return null
            val p = url.queryParameter("password") ?: return null
            return u to p
        }

        fun parseCategories(json: String): List<Category> {
            val arr = JSONTokener(json).nextValue() as? JSONArray ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.str("category_id") ?: return@mapNotNull null
                Category(id, o.str("category_name") ?: "Other")
            }
        }

        fun parseChannels(json: String): List<Channel> {
            val arr = JSONTokener(json).nextValue() as? JSONArray ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optInt("stream_id", -1)
                if (id < 0) return@mapNotNull null
                Channel(
                    streamId = id,
                    num = o.optInt("num", 0).takeIf { it > 0 } ?: (i + 1),
                    name = o.str("name")?.trim() ?: "Channel $id",
                    logo = o.str("stream_icon")?.takeIf { it.startsWith("http") },
                    epgId = o.str("epg_channel_id")?.trim()?.lowercase(),
                    categoryId = o.str("category_id"),
                )
            }
        }

        private fun JSONObject.str(key: String): String? =
            if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
    }
}
