package com.notnamedfrank.iptv.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Streams through an XMLTV file and keeps only the programmes we can actually show. */
object XmltvParser {

    fun parse(file: File, wanted: Set<String>, from: Long, to: Long): Map<String, List<Programme>> {
        val out = HashMap<String, MutableList<Programme>>()
        if (wanted.isEmpty()) return out
        try {
            file.inputStream().buffered(64 * 1024).use { input ->
                val p = Xml.newPullParser()
                runCatching { p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false) }
                // Tolerate sloppy guides (unknown entities etc.)
                runCatching { p.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true) }
                p.setInput(input, null)
                var ev = p.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && p.name == "programme") {
                        val id = p.getAttributeValue(null, "channel")?.trim()?.lowercase()
                        if (id != null && id in wanted) {
                            val start = parseTime(p.getAttributeValue(null, "start"))
                            val stop = parseTime(p.getAttributeValue(null, "stop"))
                            if (start != null && stop != null && stop > from && start < to && stop > start) {
                                val (title, desc) = readProgramme(p)
                                out.getOrPut(id) { ArrayList() }.add(Programme(start, stop, title.ifEmpty { "Untitled" }, desc))
                            }
                        }
                    }
                    ev = p.next()
                }
            }
        } catch (e: Exception) {
            // Broken or truncated guide: keep whatever we managed to read.
        }
        out.values.forEach { list -> list.sortBy { it.start } }
        return out
    }

    private fun readProgramme(p: XmlPullParser): Pair<String, String> {
        var title = ""
        var desc = ""
        while (true) {
            val e = p.next()
            if (e == XmlPullParser.END_DOCUMENT) break
            if (e == XmlPullParser.END_TAG && p.name == "programme") break
            if (e == XmlPullParser.START_TAG) {
                when (p.name) {
                    "title" -> if (title.isEmpty()) title = p.nextText().trim()
                    "desc" -> if (desc.isEmpty()) desc = p.nextText().trim().take(500)
                }
            }
        }
        return title to desc
    }

    /** XMLTV time: "20261210183000 +0100" (offset optional). */
    fun parseTime(s: String?): Long? {
        if (s == null) return null
        return try {
            val t = s.trim()
            val digitsRaw = t.takeWhile { it.isDigit() }
            if (digitsRaw.length < 12) return null
            val d = digitsRaw.padEnd(14, '0')
            val ldt = LocalDateTime.of(
                d.substring(0, 4).toInt(), d.substring(4, 6).toInt(), d.substring(6, 8).toInt(),
                d.substring(8, 10).toInt(), d.substring(10, 12).toInt(), d.substring(12, 14).toInt(),
            )
            val rest = t.substring(digitsRaw.length).trim()
            val offset = if (rest.isEmpty()) ZoneOffset.UTC else ZoneOffset.of(rest)
            ldt.toEpochSecond(offset) * 1000
        } catch (e: Exception) {
            null
        }
    }
}
