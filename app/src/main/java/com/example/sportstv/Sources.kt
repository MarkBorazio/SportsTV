package com.example.sportstv

import org.json.JSONArray
import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class Channel(val name: String, val url: String)

fun feed(name: String, id: String) = Channel(name, "https://playsza.st/player.php?id=$id")

private fun cricGo(name: String, id: String) =
    Channel("$name · CricGo", "https://playsza.ru/watch.php?id=$id")

val channels = listOf(
    feed("Fox 501 · Fox Cricket", "fox501"),
    feed("A Sports HD", "asports"),
    feed("Astro Cricket", "astrocric"),
    feed("CricLife 1", "criclife1"),
    feed("CricLife 2", "criclife2"),
    feed("CricLife 3 · Hindi", "criclife3"),
    feed("Geo Super", "geosuper"),
    feed("PTV Sports", "ptvsp"),
    feed("Sky Cricket", "crich2"),
    feed("Sony Sports Ten 1", "ten1"),
    feed("Sony Sports Ten 2", "ten2"),
    feed("Sony Sports Ten 3 · Hindi", "ten3"),
    feed("Sony Sports Ten 5", "sonysix"),
    feed("Star Sports 1", "starsp"),
    feed("Star Sports 2", "starsp2"),
    feed("Star Sports Hindi", "starsp3"),
    feed("SuperSport Cricket", "osncric"),
    feed("T Sports HD", "gtv"),
    feed("Ten Sports", "tensp"),
    feed("Willow", "willowbuzz"),
    feed("Willow Cricket", "willow"),
    feed("Willow HD", "willowhd"),
    feed("Willow Xtra", "willowextra"),

    // CricGo mirrors use a different player origin and may have different availability.
    cricGo("A Sports HD", "asports"),
    cricGo("Astro Cricket", "astrocric"),
    cricGo("Fox 501 · Fox Cricket", "fox501"),
    cricGo("Geo Super", "geosuper"),
    cricGo("PTV Sports", "ptvsp"),
    cricGo("Sky Cricket", "crich2"),
    cricGo("Sony Sports Ten 1", "ten1"),
    cricGo("Sony Sports Ten 2", "ten2"),
    cricGo("Sony Sports Ten 3 · Hindi", "ten3"),
    cricGo("Sony Sports Ten 5", "sonysix"),
    cricGo("Star Sports 1", "starsp1"),
    cricGo("Star Sports 2", "starsp2"),
    cricGo("Star Sports Hindi", "starsp3"),
    cricGo("SuperSport Cricket", "osncric"),
    cricGo("T Sports HD", "gtv"),
    cricGo("Ten Sports", "tensp"),
    cricGo("Willow Cricket", "willow"),
    cricGo("Willow Xtra", "willowextra"),
)

fun channelFor(url: String) = channels.firstOrNull { it.url == url }

fun validSource(url: String) = runCatching {
    val uri = URI(url)
    uri.scheme.equals("https", true) && uri.host != null && uri.userInfo == null
}.getOrDefault(false)

data class Stream(val url: String, val headers: Map<String, String> = emptyMap())

object Sources {
    fun resolve(url: String): Stream {
        require(validSource(url))
        if (url.startsWith(Football.matches) && "#" in url) return Football.resolve(url)
        val site = when {
            url.startsWith("https://playsza.st/player.php?") -> "https://playsza.st"
            url.startsWith("https://playsza.ru/watch.php?") -> "https://playsza.ru"
            else -> return Stream(url)
        }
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
