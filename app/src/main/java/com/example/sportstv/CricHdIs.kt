package com.example.sportstv

import java.net.URI

/** CricHD.is publishes a FreeCDN player on each live match page. */
internal object CricHdIs {
    const val home = "https://crichd.is/"
    private val path = Regex("""/[a-z0-9][a-z0-9-]*/[a-z0-9][a-z0-9-]*""")
    private val onAir = Regex("""(?is)<li\b[^>]*>.*?</li>""")
    private val scheduled = Regex("""(?is)<li\b[^>]*class="listing-row is-due"[^>]*>.*?</li>""")
    private val title = Regex("""(?is)<a\b[^>]*class="listing-what"[^>]*>(.*?)</a>""")
    private val note = Regex("""(?is)<span\b[^>]*class="(?:listing-note|air-what)"[^>]*>(.*?)</span>""")
    private val channel = Regex("""\bchannel="([A-Za-z0-9_-]{1,64})",\s*e="(\d{1,3})"""")
    private val edge = Regex("""\bea\s*=\s*"([0-9]{3}\.cdnplayer\.eu)"""")
    private val media = Regex("""var hlsUrl\s*=\s*"https://"\s*\+\s*ea\s*\+\s*"(/live/([A-Za-z0-9_-]+)/playlist\.m3u8\?id=\d+&pk=)"\s*;\s*var pk\s*=\s*"([A-Za-z0-9_-]{55,512})"""")

    fun owns(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.rawAuthority == "crichd.is" &&
            uri.rawQuery == null && uri.rawFragment == null && path.matches(uri.rawPath)
    }

    fun current(sport: String): List<Fixture> {
        require(sport == "Cricket")
        val html = Sources.read(home, null, null, Sources.browserAgent)
        return fixtures(html)
    }

    internal fun fixtures(html: String, now: Long = System.currentTimeMillis()): List<Fixture> {
        val live = onAir.findAll(html).mapNotNull { row ->
            val elements = Markup.elements(row.value).toList()
            val container = elements.firstOrNull() ?: return@mapNotNull null
            // Play stopped for rain, lunch or other breaks can still have a watch link.
            if (!container.hasClass("air") ||
                !(container.hasClass("is-air") || container.hasClass("is-pause"))) return@mapNotNull null
            val link = elements.firstOrNull { it.name == "a" && it.hasClass("air-go") }
                ?: return@mapNotNull null
            val url = home.dropLast(1) + (link.attrs["href"] ?: return@mapNotNull null)
            val name = link.attrs["aria-label"]?.removePrefix("Watch ") ?: return@mapNotNull null
            if (!owns(url)) return@mapNotNull null
            val league = note.find(row.value)?.groupValues?.get(1)?.substringAfter(" · ") ?: "Cricket"
            Fixture(Guide.label(name), url, Guide.label(league) + " · CricHD.is", now, "Cricket")
        }
        val upcoming = scheduled.findAll(html).mapNotNull { row ->
            val link = Markup.elements(row.value).firstOrNull { it.name == "a" && it.hasClass("listing-what") }
                ?: return@mapNotNull null
            val url = home.dropLast(1) + (link.attrs["href"] ?: return@mapNotNull null)
            val name = title.find(row.value)?.groupValues?.get(1) ?: return@mapNotNull null
            val start = Markup.elements(row.value).firstOrNull { it.name == "li" }
                ?.attrs?.get("data-start")?.toLongOrNull()?.takeIf { it in 1..Long.MAX_VALUE / 1000 }
                ?: return@mapNotNull null
            if (!owns(url)) return@mapNotNull null
            val league = note.find(row.value)?.groupValues?.get(1) ?: "Cricket"
            Fixture(Guide.label(name), url, Guide.label(league.substringAfter(" · ")) + " · CricHD.is",
                start * 1000, "Cricket")
        }
        return (live + upcoming).distinctBy { it.url }.toList()
            .checkedListing(html, "data-listing")
    }

    private fun embed(page: String, html: String): String {
        require(owns(page))
        if (!html.contains("https://freecdn.st/content/scripts/freecdnEmbed.js")) throw LiveLeagues.Offline()
        val match = channel.find(html) ?: throw LiveLeagues.Offline()
        return "https://freecdn.st/hembedplayer/${match.groupValues[1]}/${match.groupValues[2]}/960/540"
    }

    internal fun playlist(frame: String, html: String): String {
        val uri = URI(frame)
        require(uri.scheme == "https" && uri.rawAuthority == "freecdn.st" &&
            uri.rawQuery == null && uri.rawFragment == null &&
            uri.path.matches(Regex("""/hembedplayer/[A-Za-z0-9_-]{1,64}/\d{1,3}/960/540""")))
        val host = edge.find(html)?.groupValues?.get(1) ?: error("Missing player edge")
        val spec = media.find(html) ?: error("Unrecognized player configuration")
        require(spec.groupValues[2] == uri.path.split('/')[2])
        // The published newmips.js decoder removes the character at index 54.
        val key = spec.groupValues[3].removeRange(54, 55)
        return "https://$host${spec.groupValues[1]}$key"
    }

    fun feeds(page: String): List<Channel> {
        require(owns(page))
        embed(page, Sources.read(page, home, null, Sources.browserAgent))
        return listOf(Channel("Live broadcast", page))
    }

    fun resolve(page: String, refresh: Boolean): Stream {
        require(owns(page))
        Resolution.record(if (refresh) Resolution.Step.HTML_RETRY else Resolution.Step.INITIAL_HTML)
        val frame = embed(page, Sources.read(page, home, null, Sources.browserAgent))
        Resolution.record(Resolution.Step.EMBED_HTML)
        val url = playlist(frame, Sources.read(frame, page, null, Sources.browserAgent))
        return Stream(url, mapOf("Referer" to frame, "Origin" to "https://freecdn.st",
            "User-Agent" to Sources.browserAgent), hls = true)
    }
}
