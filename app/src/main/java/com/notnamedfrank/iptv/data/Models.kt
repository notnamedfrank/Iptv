package com.notnamedfrank.iptv.data

data class Account(val server: String, val username: String, val password: String)

data class Category(val id: String, val name: String)

data class Channel(
    val streamId: Int,
    val num: Int,
    val name: String,
    val logo: String?,
    /** XMLTV channel id, already lower-cased. */
    val epgId: String?,
    val categoryId: String?,
)

data class Programme(val start: Long, val end: Long, val title: String, val desc: String)
