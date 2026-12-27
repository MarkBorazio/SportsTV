package com.example.sportstv

import org.json.JSONArray
import org.json.JSONTokener
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

/** Structured match listings with independent channel mirrors. */
internal object LeagueSt {
    const val home = "https://league.st/"
    val sports = listOf("Football", "Basketball", "Rugby", "Hockey", "American Football")
    private val mirrors = listOf("vertex.st", "nexa.st", "kora.st")
    private val listing = Regex("""(?s)window\.matches\s*=\s*JSON\.parse\(`(.*?)`\)""")
    private val slug = Regex("""[a-z0-9-]+""")
    private val mediaField = Regex(""""src":"([^"]+)"""")

    private fun guide(sport: String): String {
        require(sport in sports)
        return home + "index.php?sport=" + URLEncoder.encode(sport, "UTF-8")
    }

    private fun channelId(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.host !in mirrors || uri.userInfo != null ||
            uri.path != "/ch" || uri.rawFragment != null) return null
        return Regex("""id=(\d+)""").matchEntire(uri.rawQuery.orEmpty())?.groupValues?.get(1)
    }

    fun owns(url: String): Boolean {
        if (channelId(url) != null) return true
        val page = url.substringBefore('#')
        val key = url.substringAfter('#', "")
        return sports.any { guide(it) == page } && slug.matches(key)
    }

    private fun matches(html: String): JSONArray {
        val raw = listing.find(html)?.groupValues?.get(1) ?: error("Match listing not found")
        return JSONTokener(raw).nextValue() as JSONArray
    }

    fun current(sport: String): List<Fixture> =
        fixtures(sport, Sources.read(guide(sport), home, null, Sources.browserAgent))

    internal fun fixtures(sport: String, html: String): List<Fixture> {
        val matches = matches(html)
        return (0 until matches.length()).mapNotNull { index ->
            val item = matches.getJSONObject(index)
            val key = item.optString("slug").takeIf(slug::matches) ?: return@mapNotNull null
            val name = item.optString("matchstr").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val start = item.optLong("startTimestamp").takeIf { it > 0 }
            val duration = item.optLong("duration").takeIf { it > 0 }?.times(60_000)
            Fixture(name, guide(sport) + "#" + key, item.optString("league") + " · League.st",
                start, sport, if (start != null && duration != null) start + duration else null)
        }.distinctBy { it.url }
    }

    fun feeds(page: String): List<Channel> {
        require(owns(page) && '#' in page)
        return feeds(page, Sources.read(page.substringBefore('#'), home, null, Sources.browserAgent))
    }

    internal fun feeds(page: String, html: String): List<Channel> {
        val key = page.substringAfter('#')
        val matches = matches(html)
        val match = (0 until matches.length()).map(matches::getJSONObject)
            .firstOrNull { it.optString("slug") == key } ?: return emptyList()
        val channels = match.optJSONArray("channels") ?: return emptyList()
        return (0 until channels.length()).mapNotNull { index ->
            val item = channels.getJSONObject(index)
            val id = item.optString("number").takeIf { it.matches(Regex("""\d+""")) } ?: return@mapNotNull null
            val links = item.optJSONArray("links") ?: return@mapNotNull null
            val url = (0 until links.length()).map(links::getString).firstOrNull { channelId(it) == id }
                ?: return@mapNotNull null
            Channel(listOf(item.optString("name"), item.optString("language")).filter { it.isNotBlank() }
                .joinToString(" · "), url)
        }.distinctBy { it.url }
    }

    fun resolve(url: String, refresh: Boolean = false): Stream =
        resolve(url, { address, parent -> Sources.read(address, parent, null, Sources.browserAgent) }, refresh)

    internal fun resolve(url: String, read: (String, String?) -> String, refresh: Boolean): Stream {
        val id = requireNotNull(channelId(url))
        Resolution.record(if (refresh) Resolution.Step.HTML_RETRY else Resolution.Step.DIRECT)
        var failure: Exception? = null
        val candidates = if (refresh) mirrors.drop(1) + mirrors.first() else mirrors
        for (mirror in candidates) {
            try {
                val root = "https://$mirror/"
                val data = JSONObject(read("${root}api/player.php?id=$id", "${root}ch?id=$id"))
                val embed = data.getString("url")
                val uri = URI(embed)
                require(uri.scheme == "https" && uri.host == "matchli.st" && uri.userInfo == null)
                val html = read(embed, root)
                val config = html.substringAfter("window.PP_CLAPPR_CONFIG=", "")
                val raw = mediaField.find(config)?.groupValues?.get(1) ?: error("Missing HLS configuration")
                val media = JSONTokener("\"$raw\"").nextValue() as String
                val target = URI(media)
                require(validSource(media) && target.host == "hls.lshls.st" && target.path == "/secure_hls.php")
                return Stream(media, mapOf("Referer" to embed, "User-Agent" to Sources.browserAgent), hls = true)
            } catch (error: Exception) {
                failure = error
            }
        }
        throw java.io.IOException("No available broadcast mirror", failure)
    }
}
