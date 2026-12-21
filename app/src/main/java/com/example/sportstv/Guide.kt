package com.example.sportstv

import android.text.Html
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Keep instants independent of display time zone, including cached fixtures.
data class Fixture(
    val title: String,
    val url: String,
    val league: String,
    val startMillis: Long?,
    val sport: String
)

object Guide {
    const val home = "https://crichd.mobile/"
    private const val cricGoHome = "https://cricgo.pro/"
    private const val footyHome = "https://www.footystreams.pk/"
    private val routes = linkedMapOf(
        "Football" to "soccer-streams",
        "Basketball" to "nba-streams",
        "NFL" to "american-football",
        "Formula 1" to "f1-streams",
        "MotoGP" to "motogp-streams",
        "UFC" to "ufc-streams-free",
        "Rugby" to "rugby-streams",
        "Darts" to "crichd-free-sports",
        "Other" to "crichd-free-sports"
    )
    val sports = listOf("Cricket") + routes.keys

    // Each mirror can be unavailable independently. Keep a successful empty schedule
    // distinct from a total network failure so the UI can offer the right recovery.
    fun fixtures(sport: String): List<Fixture> {
        val providers = when (sport) {
            "Cricket" -> listOf(
                { cricket(Sources.readPage(home)) },
                { cricGo(Sources.readPage(cricGoHome)) }
            )
            else -> listOf<() -> List<Fixture>>({
                footy(Sources.readPage(footyHome + routes.getValue(sport)), sport)
            }) + if (sport == "Football") listOf({ Football.listings(Sources.readPage(Football.schedule)) })
                else emptyList()
        }
        val results = providers.map { runCatching(it) }
        if (results.all { it.isFailure }) throw results.first().exceptionOrNull()!!
        return results.flatMap { it.getOrNull().orEmpty() }
            .distinctBy { it.url }.sortedBy { it.startMillis ?: Long.MAX_VALUE }
    }

    fun feeds(page: String): List<Channel> = when {
        page.startsWith(footyHome + "events/") -> FootyStreams.feeds(page)
        page.startsWith(Football.matches) -> Football.feeds(page, Sources.readPage(page)).map { it.first }
        page.startsWith(home) || page.startsWith(cricGoHome + "events/") -> streams(Sources.readPage(page))
        else -> emptyList()
    }

    @Suppress("DEPRECATION")
    fun label(value: String) = Html.fromHtml(value).toString().trim()

    private val utc = TimeZone.getTimeZone("UTC")
    private val iso = Regex("""(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d+)?Z""")
    private fun parseUtc(text: String, pattern: String): Long? = runCatching {
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = utc
            isLenient = false
        }.parse(text)?.time
    }.getOrNull()

    private fun instant(raw: String?): Long? = raw?.let { iso.matchEntire(it) }
        ?.groupValues?.get(1)?.let { parseUtc(it, "yyyy-MM-dd'T'HH:mm:ss") }

    private val cricketEvent = Regex("""href="(https://crichd\.mobile/[\w-]+)"[^>]*itemprop="url"[^>]*>\s*<h2[^>]*>([^<]+)""")
    private val countdown = Regex("""data-countdown=['"](\d{4}/\d{2}/\d{2}) """)
    private val kickoff = Regex("""(Today|Tomorrow|\d{2}-\d{2}-\d{4})&nbsp;\s*<span class="dt">(\d\d:\d\d)""")
    private val tournament = Regex("""rel="tag">([^<]+)""")

    private fun cricketTime(row: String): Long? {
        val (day, time) = kickoff.find(row)?.destructured ?: return null
        // The countdown has the absolute UTC date, but its seconds include a timer offset.
        val absolute = countdown.find(row)?.groupValues?.get(1)
        if (absolute != null) return parseUtc("$absolute $time", "yyyy/MM/dd HH:mm")
        if (day != "Today" && day != "Tomorrow") return parseUtc("$day $time", "dd-MM-yyyy HH:mm")
        val date = Calendar.getInstance(utc, Locale.US)
        if (day == "Tomorrow") date.add(Calendar.DAY_OF_MONTH, 1)
        val dayText = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }.format(date.time)
        return parseUtc("$dayText $time", "yyyy-MM-dd HH:mm")
    }

    fun cricket(html: String) = html.split("</tr>").mapNotNull { row ->
        val (url, title) = cricketEvent.find(row)?.destructured ?: return@mapNotNull null
        val league = tournament.find(row)?.groupValues?.get(1)?.let(::label) ?: "Cricket"
        Fixture(label(title), url, "$league · CricHD", cricketTime(row), "Cricket")
    }.distinctBy { it.url }

    private val goEvent = Regex("""href="(/events/[\w-]+)"""")
    private val goTitle = Regex("""class="item-name">([^<]+)""")
    private val goTime = Regex("""data-countdown="([^"]+)"""")
    fun cricGo(html: String) = html.split("</a>").mapNotNull { block ->
        val path = goEvent.find(block)?.groupValues?.get(1) ?: return@mapNotNull null
        val title = goTitle.find(block)?.groupValues?.get(1) ?: return@mapNotNull null
        val start = instant(goTime.find(block)?.groupValues?.get(1))
        Fixture(label(title), cricGoHome + path.drop(1), "CricGo", start, "Cricket")
    }.distinctBy { it.url }

    private val event = Regex("""href="(https://www\.footystreams\.pk/events/[\w-]+)"""")
    private val footyTime = Regex("""data-start="([^"]+)"""")
    private val team = Regex("""<img[^>]+>\s*([^<]+?)\s*</div>""")
    fun footy(html: String, sport: String) = html.split("</a>").mapNotNull { block ->
        val link = event.find(block) ?: return@mapNotNull null
        val url = link.groupValues[1]
        val card = block.substring(link.range.last + 1)
        val teams = team.findAll(card).map { label(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
        val darts = "darts" in url || teams.any { it.equals("Darts", ignoreCase = true) }
        if ((sport == "Other" && darts) || (sport == "Darts" && !darts)) return@mapNotNull null
        val title = when {
            teams.isEmpty() -> url.substringAfterLast('/').replace('-', ' ')
            darts || "/league/" in card -> teams.first()
            else -> teams.joinToString(" vs ")
        }
        val league = if (sport == "Basketball") "NBA" else sport
        Fixture(title, url, "$league · FootyStreams", instant(footyTime.find(card)?.groupValues?.get(1)), sport)
    }.distinctBy { it.url }

    private val watch = Regex(
        """<td>([^<]+)</td>\s*<td[^>]*>([^<]+)</td>\s*<td>\s*<a[^>]*href="(https://(?:playsza\.st/player|playsza\.ru/watch)\.php\?id=[\w-]+)"""")
    fun streams(html: String) = watch.findAll(html).map {
        val (name, language, url) = it.destructured
        Channel("${label(name)} · ${label(language)}", url)
    }.distinctBy { it.url }.toList()
}
