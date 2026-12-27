package com.example.sportstv

import java.net.URI
import java.text.SimpleDateFormat
import java.util.Locale

/** Guides that publish the same player session as LiveLeagues. */
internal enum class SharedGuides(val home: String, val routes: Map<String, String>) {
    JUSTIN("https://justintv.me/", linkedMapOf(
        "Football" to "football", "Basketball" to "basketball", "Baseball" to "baseball",
        "Tennis" to "tennis", "American Football" to "american-football", "Cricket" to "cricket")),
    MAIN("https://mainsports.im/", linkedMapOf(
        "Football" to "soccerstreams", "Basketball" to "nbastreams", "Baseball" to "mlbstreams",
        "Ice Hockey" to "nhlstreams", "American Football" to "nflstreams", "Tennis" to "tennisstreams",
        "Rugby" to "rugbystreams", "Boxing" to "boxingstreams", "MMA" to "mmastreams",
        "Golf" to "golfstreams", "Cricket" to "cricketstreams"));

    val sports get() = routes.keys.toList()
    private val justinPath = Regex("""/[a-z0-9-]+/stream/(?:\d+/)?[a-z0-9-]+""")
    private val mainPath = Regex("""/(?:[a-z0-9-]+/stream/[a-z0-9-]+/live|[a-z0-9-]+/\d+/[a-z0-9-]+)""")
    private val justinRows = Regex("""(?is)<a\b[^>]*class="jt-programrow[^"]*"[^>]*>.*?</a>""")
    private val mainRows = Regex("""(?is)<a\b[^>]*class="event-list-item event-card"[^>]*>.*?</a>""")
    private val clock = Regex("""(?i)(?:datetime|content)="(\d{4}-\d\d-\d\dT\d\d:\d\d(?::\d\d)?)(Z|[+-]\d\d:\d\d)"""")
    private val justinTitle = Regex("""(?is)<strong>(.*?)</strong>""")
    private val justinSport = Regex("""(?is)class="jt-context">\s*<span>([^<]+)</span>""")
    private val mainLeague = Regex("""(?is)class="event-league">([^<]+)</span>""")

    fun owns(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.rawAuthority == URI(home).rawAuthority &&
            uri.rawQuery == null && uri.rawFragment == null &&
            (if (this == JUSTIN) justinPath else mainPath).matches(uri.path)
    }

    fun current(sport: String): List<Fixture> {
        val route = routes.getValue(sport)
        val page = if (this == JUSTIN) "${home}guide/$route" else "${home}$route/live"
        return fixtures(sport, Sources.read(page, home, null, Sources.browserAgent))
    }

    internal fun fixtures(sport: String, html: String): List<Fixture> {
        require(sport in routes)
        val rows = if (this == JUSTIN) justinRows else mainRows
        return rows.findAll(html).mapNotNull { row ->
            val tag = Markup.elements(row.value).firstOrNull { it.name == "a" } ?: return@mapNotNull null
            val path = tag.attrs["href"] ?: return@mapNotNull null
            val url = home.dropLast(1) + path
            if (!owns(url)) return@mapNotNull null
            if (this == JUSTIN && justinSport.find(row.value)?.groupValues?.get(1) != sport)
                return@mapNotNull null
            val title = if (this == JUSTIN) justinTitle.find(row.value)?.groupValues?.get(1)
                else tag.attrs["data-search"]
            if (title.isNullOrBlank()) return@mapNotNull null
            val league = if (this == JUSTIN) tag.attrs["data-league"]
                else mainLeague.find(row.value)?.groupValues?.get(1)
            val time = clock.find(row.value)?.let { match ->
                val stamp = match.groupValues[1]
                val zone = match.groupValues[2].replace(":", "").replace("Z", "+0000")
                val pattern = if (stamp.length == 19) "yyyy-MM-dd'T'HH:mm:ssZ" else "yyyy-MM-dd'T'HH:mmZ"
                runCatching { SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(stamp + zone)?.time }.getOrNull()
            }
            Fixture(Guide.label(title), url, Guide.label(league ?: sport) + " · " +
                if (this == JUSTIN) "JustinTV" else "MainSports", time, sport)
        }.distinctBy { it.url }.toList().checkedListing(html,
            if (this == JUSTIN) "jt-programrow" else "event-list-item")
    }

    // Each page represents one player session. Resolve its current media only on selection.
    fun feeds(page: String): List<Channel> {
        require(owns(page))
        val html = Sources.read(page, home, null, Sources.browserAgent)
        val player = Regex("""<script[^>]+data-pldm=[^>]+>""").containsMatchIn(html)
        if (!player && ("is-offline" in html || "openOffline" in html)) throw LiveLeagues.Offline()
        require(player)
        val choices = Markup.elements(html).filter {
            if (this == JUSTIN) it.name == "a" && "data-stream-choice" in it.attrs
            else it.name == "button" && it.hasClass("stream-link")
        }.mapNotNull { it.attrs[if (this == JUSTIN) "href" else "data-uri"] }
            .map { home.dropLast(1) + it }.filter(::owns).distinct().toList()
        return if (choices.isEmpty()) listOf(Channel("Broadcast", page))
            else choices.mapIndexed { index, url -> Channel("Source ${index + 1}", url) }
    }

    fun resolve(url: String, retry: Boolean): Stream {
        require(owns(url))
        return LiveLeagues.resolvePublished(url, home, retry)
    }
}
