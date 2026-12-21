package com.example.crickettv

import org.json.JSONArray
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class Channel(val name: String, val url: String)

val channels = listOf(
    Channel("Fox 501", "https://playsza.st/player.php?id=fox501"),
)

fun channelFor(url: String) = channels.firstOrNull { it.url == url }

fun validSource(url: String) = runCatching {
    val uri = URI(url)
    uri.scheme.equals("https", true) && uri.host != null && uri.userInfo == null
}.getOrDefault(false)

data class Stream(val url: String, val headers: Map<String, String> = emptyMap())

object Sources {
    private const val site = "https://playsza.st"

    fun resolve(url: String): Stream {
        require(validSource(url))
        if (!url.startsWith("$site/player.php?")) return Stream(url)
        val channel = Regex("""\bfid\s*=\s*["']([\w-]+)["']""")
            .find(readPage(url))?.groupValues?.get(1) ?: error("Channel unavailable")
        val embed = "$site/uembed.php?v=$channel"
        val page = readPage(embed, url)
        // Read literal data only. Never evaluate site scripts.
        val literal = Regex("""return\s*\(\s*(\[[^]]+])\.join\(""")
            .find(page)?.groupValues?.get(1) ?: error("Playlist unavailable")
        val chars = JSONArray(literal)
        val playlist = (0 until chars.length()).joinToString("") { chars.getString(it) }
        require(validSource(playlist) && URI(playlist).path.endsWith(".m3u8"))
        return Stream(playlist, mapOf("Referer" to "$site/", "Origin" to site))
    }

    private fun readPage(url: String, parent: String? = null): String {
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
