package com.example.sportstv

import android.net.Uri

object FootyStreams {
    private val event = Regex("""https://www\.footystreams\.pk/events/[\w-]+/?""")
    private val watch = Regex("""(?:href|src|data-embed)\s*=\s*["'](https://[^"'<>\s]+)["']""", RegexOption.IGNORE_CASE)
    private val wrapper = Regex("""https://playeraio\.top/[\w/-]+""")
    private val broadcaster = Regex("""https://(?:playsza\.st/player|playsza\.ru/watch)\.php\?id=[\w-]+""")

    fun feeds(page: String): List<Channel> {
        require(event.matches(page))
        val html = Sources.readPage(page)
        val links = nativeLinks(html).toMutableList()
        // Only inspect the linked player pages. Never run scripts or follow ads.
        addresses(html).filter { wrapper.matches(it) }.distinct().take(4).forEach { url ->
            val player = runCatching { Sources.readPage(url, page) }.getOrNull() ?: return@forEach
            links += nativeLinks(player)
        }
        return links.distinct().mapIndexed { index, url ->
            channelFor(url) ?: Channel("Feed ${index + 1}", url)
        }
    }

    private fun addresses(html: String) = watch.findAll(html).map {
        it.groupValues[1].replace("&amp;", "&")
    }

    internal fun nativeLinks(html: String): List<String> = addresses(html).mapNotNull { address ->
        val url = if (address.startsWith("https://playeraio.top/player.php?")) {
            Uri.parse(address).getQueryParameter("url") ?: return@mapNotNull null
        } else address
        if (broadcaster.matches(url)) return@mapNotNull url
        val uri = Uri.parse(url)
        if (validSource(url) && uri.host in setOf("www.footystreams.pk", "playeraio.top", "streamer.st") &&
            uri.lastPathSegment?.substringAfterLast('.') in setOf("m3u8", "mpd", "mp4")) url else null
    }.distinct().toList()
}
