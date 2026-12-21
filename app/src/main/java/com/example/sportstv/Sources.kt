package com.example.sportstv

import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

fun validSource(url: String) = runCatching {
    val uri = URI(url)
    uri.scheme.equals("https", true) && uri.host != null && uri.userInfo == null
}.getOrDefault(false)

data class Stream(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val videoOnly: Boolean = false,
    val sbsSegments: Boolean = false
)

object Sources {
    fun resolve(url: String): Stream {
        require(validSource(url))
        return Website.forUrl(url)?.resolve(url) ?: Stream(url)
    }

    internal fun readPage(url: String, parent: String? = null): String {
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.useCaches = false
            parent?.let { connection.setRequestProperty("Referer", it) }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
