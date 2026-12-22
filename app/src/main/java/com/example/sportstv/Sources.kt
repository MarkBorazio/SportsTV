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
    val pngSegments: Boolean = false,
    val segmentList: Boolean = false
)

object Sources {
    fun isStreamerPlaylist(url: String): Boolean {
        val uri = URI(url)
        return uri.host?.endsWith(".indianservers.st") == true && uri.path.endsWith(".m3u8")
    }

    fun resolve(url: String, refresh: Boolean = false): Stream {
        require(validSource(url))
        val provider = Website.forUrl(url)
        if (provider?.player != null) {
            if (refresh) {
                Playsza.invalidate(url)
                Resolution.record(Resolution.Step.HTML_RETRY)
            }
            return provider.resolve(url)
        }
        if (refresh && url.startsWith(Football.matches)) return Football.resolve(url, true)
        if (FootyPlayer.supports(url)) return FootyPlayer.resolve(url, refresh = refresh)
        if (provider != Website.SBS) Resolution.record(Resolution.Step.DIRECT)
        if (isStreamerPlaylist(url)) {
            return Stream(url, mapOf("Origin" to "https://streamer.st"), pngSegments = true)
        }
        return provider?.resolve(url) ?: Stream(url)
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
