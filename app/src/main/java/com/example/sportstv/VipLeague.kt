package com.example.sportstv

import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale

internal object VipLeague {
    const val home = "https://vipleague.gd/"
    val sports = listOf("Football", "Basketball", "Baseball", "American Football", "Ice Hockey",
        "Tennis", "Rugby", "Boxing", "Golf", "Motorsports", "Darts", "Snooker", "Volleyball",
        "Aussie Rules", "Cycling", "Cricket")
    private val path = Regex("""/stream/[a-z0-9-]+/(?:\d+/)?[a-z0-9-]+""")
    private val rows = Regex("""(?is)<a\b[^>]*class="vp-game[^"]*"[^>]*>.*?</a>""")
    private val title = Regex("""(?is)class="vip-match"[^>]*>([^<]+)</span>""")
    private val clock = Regex("""(?i)datetime="(\d{4}-\d\d-\d\dT\d\d:\d\d)(Z|[+-]\d\d:\d\d)"""")

    fun owns(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.rawAuthority == "vipleague.gd" &&
            uri.rawQuery == null && uri.rawFragment == null && path.matches(uri.path)
    }

    fun current(sport: String): List<Fixture> =
        fixtures(sport, Sources.read(home + if (sport == "Cricket") "fixtures/cricket" else "schedule",
            home, null, Sources.browserAgent))

    internal fun fixtures(sport: String, html: String): List<Fixture> {
        require(sport in sports)
        return rows.findAll(html).mapNotNull { row ->
            val tag = Markup.elements(row.value).firstOrNull { it.name == "a" } ?: return@mapNotNull null
            if (tag.attrs["data-sport"] != sport) return@mapNotNull null
            val url = home.dropLast(1) + (tag.attrs["href"] ?: return@mapNotNull null)
            if (!owns(url)) return@mapNotNull null
            val name = title.find(row.value)?.groupValues?.get(1) ?: return@mapNotNull null
            val time = clock.find(row.value)?.let {
                val stamp = it.groupValues[1] + it.groupValues[2].replace(":", "").replace("Z", "+0000")
                runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mmZ", Locale.US)
                    .apply { isLenient = false }.parse(stamp)?.time }.getOrNull()
            }
            Fixture(Guide.label(name), url, Guide.label(tag.attrs["data-league"] ?: sport) + " · VIPLeague", time, sport)
        }.distinctBy { it.url }.toList().checkedListing(html, "vp-game")
    }

    fun feeds(page: String): List<Channel> {
        require(owns(page))
        val html = Sources.read(page, home, null, Sources.browserAgent)
        if ("is-offline" in html || "openOffline" in html) throw LiveLeagues.Offline()
        require(Regex("""<script[^>]+data-pldm=[^>]+>""").containsMatchIn(html))
        val choices = Markup.elements(html).filter { it.name == "a" && "data-stream-choice" in it.attrs }
            .mapNotNull { it.attrs["href"] }.map { home.dropLast(1) + it }.filter(::owns).distinct().toList()
        return if (choices.isEmpty()) listOf(Channel("Broadcast", page))
            else choices.mapIndexed { index, url -> Channel("Source ${index + 1}", url) }
    }

    fun resolve(url: String, retry: Boolean): Stream {
        require(owns(url))
        return LiveLeagues.resolvePublished(url, home, retry)
    }
}
