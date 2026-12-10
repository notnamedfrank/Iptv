package com.notnamedfrank.iptv.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("iptv", Context.MODE_PRIVATE)

    var account: Account?
        get() {
            val server = sp.getString("server", null) ?: return null
            return Account(server, sp.getString("user", "") ?: "", sp.getString("pass", "") ?: "")
        }
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("server").remove("user").remove("pass")
            } else {
                e.putString("server", v.server).putString("user", v.username).putString("pass", v.password)
            }
            e.apply()
        }

    var favorites: Set<Int>
        get() = (sp.getStringSet("favs", emptySet()) ?: emptySet()).mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = sp.edit().putStringSet("favs", v.map { it.toString() }.toSet()).apply()

    /** "ts" (MPEG-TS) or "m3u8" (HLS). */
    var streamFormat: String
        get() = sp.getString("format", "ts") ?: "ts"
        set(v) = sp.edit().putString("format", v).apply()

    var lastCategory: String?
        get() = sp.getString("category", null)
        set(v) = sp.edit().putString("category", v).apply()

    var userAgent: String
        get() = sp.getString("ua", null)?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT
        set(v) = sp.edit().putString("ua", v).apply()

    companion object {
        // Widely accepted by IPTV panels; some block unknown players.
        const val DEFAULT_USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"
    }
}
