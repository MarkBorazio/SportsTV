package com.example.sportstv

import android.net.Uri

object FootyStreams {
    private val event = Regex("""https://www\.footystreams\.pk/events/[\w-]+/?""")
    private val watch = Regex("""(?:href|src|data-embed)\s*=\s*["']((?:https://|/player\.php\?)[^"'<>\s]+)["']""", RegexOption.IGNORE_CASE)
    private val wrapper = Regex("""https://playeraio\.top/[\w/-]+""")
    private val broadcaster = Regex("""https://(?:playsza\.st/player|playsza\.ru/watch)\.php\?id=[\w-]+""")

    private val embed = Regex("""https://streamer\.st/embed/(?:[\w-]+/)*[\w-]+/?""")
    class NoLinksPublished : Exception()
    class WebPlayerOnly : Exception()

    fun feeds(page: String, refresh: Boolean = false) = feeds(page, Sources::readPage, refresh)

    // This broadcaster carries scheduled sessions, not a continuous event-only feed.
    internal fun feeds(page: String, read: (String, String?) -> String, refresh: Boolean): List<Channel> {
        if (page.trimEnd('/') != Guide.footyHome + "events/world-darts-championship")
            return discover(page, read)
        val alternate = Provider.SPORT1.channels.map { it.copy(name = "${it.name} · Scheduled coverage") }
        if (!refresh && alternate.isNotEmpty()) return alternate
        val published = try {
            discover(page, read)
        } catch (error: Exception) {
            if (alternate.isEmpty() || error !is WebPlayerOnly && error !is NoLinksPublished &&
                error !is java.io.IOException) throw error
            emptyList()
        }
        return (published + alternate).distinctBy { it.url }
    }

    internal fun discover(page: String, read: (String, String?) -> String): List<Channel> {
        require(event.matches(page))
        val html = read(page, null)
        val links = nativeLinks(html).toMutableList()
        links += targets(html).filter(FootyPlayer::supports)
        val embeds = linkedMapOf<String, String>()
        // Only inspect the linked player pages. Never run scripts or follow ads.
        val players = addresses(html).filter { wrapper.matches(it) }.distinct().toList()
        if (players.isEmpty() && links.isEmpty() && !html.contains("playeraio.top") &&
            html.contains("data-countdown")) throw NoLinksPublished()
        var failed = false
        players.forEach { url ->
            val player = try {
                read(url, page)
            } catch (_: java.io.IOException) {
                failed = true
                return@forEach
            }
            links += targets(player).filter(FootyPlayer::supports)
            links += nativeLinks(player)
            targets(player).filter { embed.matches(it) }.forEach { embeds[it] = url }
        }
        if (links.isEmpty() && embeds.isNotEmpty()) {
            var loaded = false
            for ((address, parent) in embeds.entries.take(4)) {
                val html = runCatching { read(address, parent) }.getOrNull() ?: continue
                loaded = true
                links += nativeLinks(html)
            }
            if (!loaded) throw java.io.IOException("Could not load the embedded player")
            if (links.isEmpty() && !failed) throw WebPlayerOnly()
        }
        if (links.isEmpty() && failed) throw java.io.IOException("Player lookup failed")
        return links.distinct().mapIndexed { index, url ->
            channelFor(url) ?: Channel("Feed ${index + 1}", url)
        }
    }

    private fun addresses(html: String) = watch.findAll(html).map {
        it.groupValues[1].replace("&amp;", "&")
    }

    private fun targets(html: String) = addresses(html).mapNotNull { raw ->
        val address = if (raw.startsWith("/player.php?")) "https://playeraio.top$raw" else raw
        val url = if (address.startsWith("https://playeraio.top/player.php?")) {
            Uri.parse(address).getQueryParameter("url") ?: return@mapNotNull null
        } else address
        url.substringBefore('#')
    }

    internal fun nativeLinks(html: String): List<String> = targets(html).mapNotNull { url ->
        if (broadcaster.matches(url) || (validSource(url) && Sources.isStreamerPlaylist(url))) return@mapNotNull url
        val uri = Uri.parse(url)
        if (validSource(url) && uri.host in setOf("www.footystreams.pk", "playeraio.top", "streamer.st") &&
            uri.lastPathSegment?.substringAfterLast('.') in setOf("m3u8", "mpd", "mp4")) url else null
    }.distinct().toList()
}
