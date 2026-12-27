package com.example.sportstv

import org.json.JSONTokener
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** LiveTV's published broadcast guide and its native HLS player configuration. */
internal object LiveTv {
    class Ended : java.io.IOException()
    private val ldJson = Regex("""(?is)<script\b[^>]*type\s*=\s*["']application/ld\+json["'][^>]*>(.*?)</script>""")
    private val completed = Regex(""""eventStatus"\s*:\s*"https?://schema\.org/EventCompleted"""")
    internal fun hasCompletedEvent(html: String) = ldJson.findAll(html).any {
        it.groupValues[1].contains("BroadcastEvent") && completed.containsMatchIn(it.groupValues[1])
    }
    const val home = "https://livetv.sx/"
    private val routes = linkedMapOf("Football" to 1, "Ice Hockey" to 2, "Basketball" to 3, "Tennis" to 4, "Cricket" to 41)
    val sports = routes.keys.toList()
    private val event = Regex("""/enx/eventinfo/\d+_[a-z0-9_]+/""")
    private val player = Regex("""/webplayer2\.php\?t=tvope&c=\d+&lang=en&eid=\d+&lid=\d+&ci=\d+&si=\d+""")
    private val date = Regex("""(?is)<span class="date">\s*(Today|Tomorrow)\s*\((\d{1,2})\s+(\w+),[^<]*</span>""")
    private val offset = Regex("""UTC\s*([+-]\d{1,2})(?::(\d{2}))?""")
    private val desc = Regex("""(?is)<span class="evdesc">\s*(?:(\d{1,2}\s+\w+)\s+at\s+)?(\d{1,2}:\d{2})\s*(?:<br\s*/?>)?\s*\((.*?)\)\s*</span>""")
    private val title = Regex("""(?is)<a\b[^>]*href=["'](/enx/eventinfo/\d+_[a-z0-9_]+/)["'][^>]*>([^<]+)</a>""")
    private val icon = Regex("""(?i)alt=["']([^"']+)["']""")

    fun owns(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (uri.scheme != "https" || uri.host != "livetv.sx" || uri.userInfo != null) return false
        return (uri.rawQuery == null && uri.rawFragment == null && event.matches(uri.path)) ||
            (uri.rawFragment == null && player.matches(uri.rawPath + "?" + uri.rawQuery))
    }

    fun current(sport: String): List<Fixture> {
        val page = home + "enx/allupcomingsports/${routes.getValue(sport)}/"
        return listings(sport, Sources.read(page, home, null, Sources.browserAgent))
    }

    internal fun listings(sport: String, html: String, now: Long = System.currentTimeMillis()): List<Fixture> {
        val zone = offset.find(html)?.let {
            val hours = it.groupValues[1].toInt()
            val minutes = it.groupValues[2].toIntOrNull() ?: 0
            TimeZone.getTimeZone(String.format(Locale.US, "GMT%+03d:%02d", hours, minutes))
        } ?: return emptyList<Fixture>().checkedListing(html, "UTC")
        val headings = date.findAll(html).toList()
        val year = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = now }.get(Calendar.YEAR)
        val results = mutableListOf<Fixture>()
        val today = headings.firstOrNull()?.let { "${it.groupValues[2]} ${it.groupValues[3]}" }
            ?: return emptyList<Fixture>().checkedListing(html, "/enx/eventinfo/")
        for (block in Regex("""(?is)<table\b[^>]*>\s*<tr>\s*<td\b[^>]*>\s*<img\b.*?</table>""").findAll(html)) {
            val row = block.value
            val competition = icon.find(row)?.groupValues?.get(1) ?: continue
            val match = title.find(row) ?: continue
            val details = desc.find(row) ?: continue
            val publishedDay = details.groupValues[1]
            // Live rows can include other sports. Upcoming rows belong to the requested sport page.
            if (publishedDay.isEmpty() && !competition.startsWith("$sport.", ignoreCase = true)) continue
            val day = publishedDay.ifEmpty { today }
            val dateText = "$day $year ${details.groupValues[2]}"
            val format = SimpleDateFormat("d MMMM yyyy H:mm", Locale.US).apply { timeZone = zone; isLenient = false }
            val time = runCatching { format.parse(dateText)?.time }.getOrNull() ?: continue
            val adjusted = if (time < now - 180L * 86400000) {
                Calendar.getInstance(zone, Locale.US).apply { timeInMillis = time; add(Calendar.YEAR, 1) }.timeInMillis
            } else time
            val league = if (publishedDay.isEmpty()) competition.removePrefix("$sport. ") else details.groupValues[3]
            results += Fixture(Guide.label(match.groupValues[2]), home.dropLast(1) + match.groupValues[1],
                Guide.label(league) + " · LiveTV", adjusted, sport)
        }
        return results.distinctBy { it.url }.checkedListing(html, "/enx/eventinfo/")
    }

    fun feeds(page: String): List<Channel> {
        require(owns(page) && player.matches(URI(page).rawPath + "?" + URI(page).rawQuery).not())
        return parseFeeds(Sources.read(page, home, null, Sources.browserAgent))
    }

    internal fun parseFeeds(html: String): List<Channel> {
        val feeds = html.split(Regex("""(?i)</tr\s*>""")).mapNotNull { row ->
            val path = Markup.elements(row).firstOrNull { it.name == "a" && player.matches(it.attrs["href"].orEmpty()) }
                ?.attrs?.get("href") ?: return@mapNotNull null
            val name = Regex("""(?is)class="lnktyt"[^>]*>.*?<span[^>]*>(.*?)</span>""")
                .find(row)?.groupValues?.get(1)?.let(Guide::label)?.takeIf { it.isNotBlank() }
            Channel(name ?: "Broadcast", home.dropLast(1) + path)
        }.distinctBy { it.url }.mapIndexed { index, channel -> channel.copy(name = "${channel.name} · ${index + 1}") }
        if (feeds.isEmpty() && hasCompletedEvent(html)) throw Ended()
        return feeds.checkedListing(html, "webplayer2.php")
    }

    fun resolve(url: String, refresh: Boolean = false): Stream = resolve(url, Sources::readPage, refresh)

    internal fun resolve(url: String, read: (String, String?) -> String, refresh: Boolean): Stream {
        require(owns(url))
        val uri = URI(url)
        require(player.matches(uri.rawPath + "?" + uri.rawQuery))
        Resolution.record(if (refresh) Resolution.Step.HTML_RETRY else Resolution.Step.INITIAL_HTML)
        val page = home + "export/webplayer.iframe.php?" + uri.rawQuery
        val html = read(page, url)
        val frame = Markup.elements(html).filter { it.name == "iframe" }.mapNotNull { it.attrs["src"] }
            .map { if (it.startsWith("//")) "https:$it" else it }
            .firstOrNull { address ->
                val target = runCatching { URI(address) }.getOrNull()
                target?.scheme == "https" && target.userInfo == null &&
                    target.host?.matches(Regex("""emb\.tvp\d+\.xyz""")) == true && target.path == "/p2p/"
            } ?: error("No supported broadcast player")
        Resolution.record(Resolution.Step.EMBED_HTML)
        val config = read(frame, page)
        val marker = config.indexOf("window.__p2pPlayer")
        require(marker >= 0)
        val start = config.indexOf('{', marker)
        require(start >= 0)
        val json = JSONTokener(config.substring(start)).nextValue() as org.json.JSONObject
        val raw = json.getString("stream")
        val media = if (raw.startsWith("//")) "https:$raw" else raw
        require(validSource(media) && URI(media).path.endsWith(".m3u8"))
        val origin = URI(frame).let { "https://${it.host}" }
        return Stream(media, mapOf("Referer" to frame, "Origin" to origin, "User-Agent" to Sources.browserAgent))
    }
}
