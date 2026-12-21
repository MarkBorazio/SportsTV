package com.example.sportstv

import org.json.JSONArray
import java.net.URI

/** Both cricket sites use the same embed format, hosted on different origins. */
object Playsza {
    fun resolve(url: String): Stream {
        val site = "https://${URI(url).host}"
        val channel = Regex("""\bfid\s*=\s*["']([\w-]+)["']""")
            .find(Sources.readPage(url))?.groupValues?.get(1) ?: error("Channel unavailable")
        val embed = "$site/uembed.php?v=$channel"
        val page = Sources.readPage(embed, url)
        // Read literal data only. Never evaluate site scripts.
        val literal = Regex("""return\s*\(\s*(\[[^]]+])\.join\(""")
            .find(page)?.groupValues?.get(1) ?: error("Playlist unavailable")
        val chars = JSONArray(literal)
        val playlist = (0 until chars.length()).joinToString("") { chars.getString(it) }
        require(validSource(playlist) && URI(playlist).path.endsWith(".m3u8"))
        return Stream(playlist, mapOf("Referer" to "$site/", "Origin" to site), channelFor(url)?.videoOnly == true)
    }
}
