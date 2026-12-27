package com.example.sportstv

import android.net.Uri
import org.json.JSONObject

object Football {
    const val schedule = "https://crichd.sbs/schedule/football/"
    const val matches = "https://crichd.sbs/live/"
    private val league = Regex("""class="ch-league-cell"><a[^>]*>([^<]+)""")
    private val fixture = Regex("""href="(https://crichd\.sbs/live/[\w-]+/)"[^>]*>\s*<span class="ch-match-title">([^<]+)""")
    private val timestamp = Regex("""data-ts="(\d+)"""")

    private const val refreshTable = "https://crichd.sbs/wp-admin/admin-ajax.php?action=ch_refresh_table&league=football&sport=football"

    // The public refresh endpoint returns just the schedule rows.
    internal fun currentListings(read: (String, String?) -> String = Sources::readPage): List<Fixture> =
        runCatching { listings(read(refreshTable, schedule)) }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: read(schedule, null).let { listings(it).checkedListing(it, "<table") }

    fun listings(html: String): List<Fixture> = html.split("</tr>").mapNotNull { row ->
        val (url, title) = fixture.find(row)?.destructured ?: return@mapNotNull null
        val competition = league.find(row)?.groupValues?.get(1)?.let(Guide::label) ?: "Football"
        val seconds = timestamp.find(row)?.groupValues?.get(1)?.toLongOrNull()
        Fixture(Guide.label(title), url, "$competition · CricHD",
            seconds?.takeIf { it in 1..9999999999L }?.times(1000L), "Football")
    }.distinctBy { it.url }

    // Keep the fixture and server identifier, not a temporary playlist, in preferences.
    fun feeds(page: String, html: String): List<Pair<Channel, String>> =
        Markup.elements(html).mapNotNull { tag ->
            val address = tag.attrs["data-embed"] ?: return@mapNotNull null
            val embed = Uri.parse(address)
            if (embed.scheme != "https" || embed.host != "ondemand.st" ||
                embed.path != "/player/hls/" || embed.userInfo != null) return@mapNotNull null
            val url = embed.getQueryParameter("url") ?: return@mapNotNull null
            val media = Uri.parse(url)
            if (!validSource(url) || media.host != "messi.damitv.st" ||
                media.path?.endsWith(".m3u8") != true) return@mapNotNull null
            val name = embed.getQueryParameter("name") ?: "Football"
            val key = Uri.encode(media.lastPathSegment ?: return@mapNotNull null)
            Channel(name, "$page#$key") to url
        }.distinctBy { it.first.url }.toList()

    fun resolve(url: String): Stream = resolve(url, false)

    internal fun directPlaylist(url: String): String? {
        // Only the verified /c/ filename format is reversible. Never reuse a session query.
        val filename = url.substringAfter('#', "")
        if (!Regex("""[a-f0-9]{10}\.m3u8""").matches(filename)) return null
        return "https://messi.damitv.st/c/$filename"
    }

    internal fun resolve(url: String, refresh: Boolean): Stream {
        val page = url.substringBefore('#')
        require(Regex("""https://crichd\.sbs/live/[\w-]+/""").matches(page))
        val direct = directPlaylist(url)
        Resolution.record(when {
            direct == null -> Resolution.Step.INITIAL_HTML
            refresh -> Resolution.Step.HTML_FALLBACK
            else -> Resolution.Step.DIRECT
        })
        val playlist = direct?.takeUnless { refresh }
            ?: feeds(page, Sources.readPage(page)).first { it.first.url == url }.second
        val parent = "https://ondemand.st/"
        val session = JSONObject(Sources.read("https://messi.damitv.st/papi/ch-token", parent, null, Sources.browserAgent))
        return Stream(playbackUrl(playlist, session), mapOf("Referer" to parent, "Origin" to parent.dropLast(1), "User-Agent" to Sources.browserAgent),
            pngSegments = true)
    }

    internal fun playbackUrl(playlist: String, session: JSONObject): String {
        val token = session.getString("tk")
        val expiry = session.getLong("e")
        require(token.isNotBlank() && !session.isNull("tk") && expiry > 0)
        return Uri.parse(playlist).buildUpon().clearQuery()
            .appendQueryParameter("ct", token)
            .appendQueryParameter("e", expiry.toString())
            .build().toString()
    }
}
