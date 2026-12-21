package com.example.sportstv

import android.net.Uri

object Football {
    const val schedule = "https://crichd.sbs/schedule/football/"
    const val matches = "https://crichd.sbs/live/"
    private val league = Regex("""class="ch-league-cell"><a[^>]*>([^<]+)""")
    private val fixture = Regex("""href="(https://crichd\.sbs/live/[\w-]+/)"[^>]*>\s*<span class="ch-match-title">([^<]+)""")
    private val timestamp = Regex("""data-ts="(\d+)"""")
    private val server = Regex("""data-embed="(https://ondemand\.st/player/hls/\?[^"]+)"""")

    fun listings(html: String): List<Fixture> = html.split("</tr>").mapNotNull { row ->
        val (url, title) = fixture.find(row)?.destructured ?: return@mapNotNull null
        val competition = league.find(row)?.groupValues?.get(1)?.let(Guide::label) ?: "Football"
        val seconds = timestamp.find(row)?.groupValues?.get(1)?.toLongOrNull()
        Fixture(Guide.label(title), url, "$competition · CricHD",
            seconds?.takeIf { it in 1..9999999999L }?.times(1000L), "Football")
    }.distinctBy { it.url }

    // Keep the fixture and server identifier, not a temporary playlist, in preferences.
    fun feeds(page: String, html: String): List<Pair<Channel, String>> =
        server.findAll(html).mapNotNull { match ->
            val embed = Uri.parse(match.groupValues[1].replace("&amp;", "&"))
            val url = embed.getQueryParameter("url") ?: return@mapNotNull null
            val media = Uri.parse(url)
            if (!validSource(url) || media.host != "messi.damitv.st" ||
                media.path?.endsWith(".m3u8") != true) return@mapNotNull null
            val name = embed.getQueryParameter("name") ?: "Football"
            val key = Uri.encode(media.lastPathSegment ?: return@mapNotNull null)
            Channel(name, "$page#$key") to url
        }.distinctBy { it.first.url }.toList()

    fun resolve(url: String): Stream {
        val page = url.substringBefore('#')
        require(Regex("""https://crichd\.sbs/live/[\w-]+/""").matches(page))
        val playlist = feeds(page, Sources.readPage(page)).first { it.first.url == url }.second
        return Stream(playlist, mapOf("Referer" to "https://ondemand.st/", "Origin" to "https://ondemand.st"))
    }
}
