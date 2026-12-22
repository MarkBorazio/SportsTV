package com.example.sportstv

import org.json.JSONObject
import java.io.IOException
import java.net.URI

/** Follow only published player frames. Resolve temporary media just before playback. */
internal object FootyPlayer {
    private val viv = Regex("""https://vivtops\.st/frame/[\w-]+(?:\?source=\d+)?""")
    private val ec = Regex("""https://streamec\.st/embed/ch\d+\.php""")
    private val frame = Regex("""<iframe\b[^>]*?\bsrc\s*=\s*["']([^"'<>]+)["']""", RegexOption.IGNORE_CASE)
    private val options = Regex("""<script[^>]*\bid=["']player-options["'][^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
    private val cdn = Regex("""\bconst\s+cdnUrl\s*=\s*["'](https://edgestream\d+\.pro/sh/access/[^"'\s]+)["']""")

    fun supports(url: String) = viv.matches(url) || ec.matches(url)

    private val directViv = Regex("""https://vivtops\.st/frame/(espn-\d+)\?source=0""")
    private val grantUrl = Regex("""https://edgestream\d+\.pro/sh/access/[^"\s]+""")

    fun resolve(url: String, refresh: Boolean = false): Stream = resolve(url, Sources::readPage, refresh)

    internal fun resolve(url: String, read: (String, String?) -> String, refresh: Boolean = true): Stream {
        require(supports(url))
        fun child(parent: String, allowed: Regex, referrer: String? = null): String = frame.findAll(read(parent, referrer))
            .map { URI(parent).resolve(it.groupValues[1].replace("&amp;", "&")).toString() }
            .firstOrNull { allowed.matches(it) } ?: throw IOException("Missing player frame")
        if (viv.matches(url)) {
            val origin = "https://clapperlatest.universaltokenforall.st"
            val headers = mapOf("Origin" to origin, "Referer" to "$origin/")
            if (!refresh) directViv.matchEntire(url)?.let {
                Resolution.record(Resolution.Step.DIRECT)
                return Stream("https://hlslatest.universaltokenforall.st/live/${it.groupValues[1]}/index.m3u8",
                    headers, pngSegments = true)
            }
            Resolution.record(if (directViv.matches(url)) Resolution.Step.HTML_FALLBACK else Resolution.Step.INITIAL_HTML)
            val player = child(url, Regex("""https://clapperlatest\.universaltokenforall\.st/frame/[\w-]+(?:\?source=\d+)?"""))
            val config = options.find(read(player, url))?.groupValues?.get(1) ?: throw IOException("Missing player settings")
            val playlist = JSONObject(config).getString("source")
            require(validSource(playlist) && URI(playlist).host == "hlslatest.universaltokenforall.st")
            return Stream(playlist, headers, pngSegments = true)
        }
        Resolution.discovery()
        val center = child(url, Regex("""https://embedcenter\.st/embed/ch\d+\.php"""))
        val player = child(center, Regex("""https://embedcenter\.st/embed/hls_co\.php\?stream=[\w-]+"""), url)
        // Reuse the player's public renewal route. Keep the embedded bootstrap as fallback.
        val grant = if (refresh) null else runCatching {
            Resolution.record(Resolution.Step.DIRECT)
            JSONObject(read("$player&grant=1", player)).getString("url").takeIf(grantUrl::matches)
        }.getOrNull()
        if (grant == null) Resolution.record(Resolution.Step.HTML_FALLBACK)
        val endpoint = grant ?: cdn.find(read(player, center))?.groupValues?.get(1)
            ?: throw IOException("Missing live playlist")
        return Stream(endpoint, mapOf("Origin" to "https://embedcenter.st", "Referer" to "https://embedcenter.st/"),
            pngSegments = true, segmentList = true)
    }

    fun playlist(text: String): String = buildString {
        val data = JSONObject(text)
        val rows = data.getJSONArray("segments")
        require(rows.length() in 1..100)
        val first = rows.getJSONObject(0).getLong("sn")
        appendLine("#EXTM3U")
        appendLine("#EXT-X-VERSION:3")
        appendLine("#EXT-X-TARGETDURATION:${data.getInt("target_duration")}")
        appendLine("#EXT-X-MEDIA-SEQUENCE:$first")
        var cc = rows.getJSONObject(0).getInt("cc")
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val url = row.getString("url")
            require(validSource(url) && row.getLong("sn") == first + i)
            require(URI(url).host.matches(Regex("""[a-zA-Z0-9.-]+\.tiktokcdn(?:-[a-z]+)?\.com""")))
            if (row.getInt("cc") != cc) appendLine("#EXT-X-DISCONTINUITY")
            cc = row.getInt("cc")
            appendLine("#EXTINF:${row.getDouble("duration")},")
            appendLine(url)
        }
    }
}
