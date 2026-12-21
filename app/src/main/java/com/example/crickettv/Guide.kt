package com.example.crickettv

import android.text.Html

// Only follow CricHD programme and channel links, never ads or embedded scripts.
object Guide {
    const val home = "https://crichd.mobile/"
    private val listing = Regex(
        """<a href="(https://crichd\.mobile/(?:channels/)?[\w-]+)"[^>]*?title="([^"]+) Live Streaming"([^>]*)>""")
    private val kickoff = Regex("""(Today|Tomorrow|\d{2}-\d{2}-\d{4})&nbsp;\s*<span class="dt">(\d\d:\d\d)""")
    private val watch = Regex(
        """<td>([^<]+)</td>\s*<td>([^<]+)</td>\s*<td>\s*<a href="https://playsza\.st/player\.php\?id=([\w-]+)"""")

    @Suppress("DEPRECATION")
    private fun label(value: String) = Html.fromHtml(value).toString().trim()

    fun listings(html: String): List<Channel> {
        val events = mutableListOf<Channel>()
        val stations = mutableListOf<Channel>()
        for (match in listing.findAll(html)) {
            val (url, title, attributes) = match.destructured
            if (url.startsWith(home + "channels/")) {
                stations.add(Channel(label(title), url))
            } else if ("itemprop=\"url\"" in attributes) {
                val start = match.range.last + 1
                val block = html.substring(start, minOf(start + 650, html.length)).substringBefore("</tr>")
                val time = kickoff.find(block)?.let { "\n${it.groupValues[1]}  ${it.groupValues[2]} UTC" }.orEmpty()
                events.add(Channel(label(title) + time, url))
            }
        }
        return (events + stations).distinctBy { it.url }
    }

    fun streams(html: String) = watch.findAll(html).map {
        val (name, language, id) = it.destructured
        feed("${label(name)} · ${label(language)}", id)
    }.distinctBy { it.url }.toList()
}
