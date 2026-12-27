package com.example.sportstv

import android.net.Uri
import android.os.SystemClock
import org.json.JSONArray
import java.io.IOException
import java.net.URI

/** Keep short-lived routes in memory only, keyed by the complete site and channel URL. */
object Playsza {
    private val routes = PlayszaRoutes()

    fun invalidate(url: String) = routes.invalidate(url)
    fun invalidateAll() = routes.invalidate(null)

    fun resolve(url: String): Stream = resolve(url, false)

    internal fun resolve(url: String, refresh: Boolean): Stream {
        if (refresh) {
            invalidate(url)
            Resolution.record(Resolution.Step.HTML_RETRY)
        }
        val site = "https://${URI(url).host}"
        val listing = channelFor(url)
        val playlist = routes.playlist(url, listing == null || Availability.status(listing) == Availability.Status.LIVE,
            if (refresh) null else Catalog.embed(url))
        return Stream(playlist, mapOf("Referer" to "$site/", "Origin" to site), listing?.videoOnly == true)
    }
}

internal class PlayszaRoutes(
    private val read: (String, String?) -> String = Sources::readPage,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
    private val now: () -> Long = System::currentTimeMillis
) {
    private class Route(val channel: String, val learned: Long, val playlist: String, val fetched: Long, val expiry: Long)
    private val routes = android.util.LruCache<String, Route>(128)
    private var revision = 0L
    private val fid = Regex("""\bfid\s*=\s*["']([\w-]+)["']""")
    private val literal = Regex("""return\s*\(\s*(\[[^]]+])\.join\(""")

    @Synchronized fun invalidate(url: String?) {
        revision++
        if (url == null) routes.evictAll() else routes.remove(url)
    }

    fun playlist(url: String, reuse: Boolean, embed: String? = null): String {
        val (generation, saved) = synchronized(this) { revision to routes.get(url) }
        val time = elapsed()
        val recent = saved?.takeIf { time - it.learned < 900_000L }
        val candidate = recent?.channel ?: embed
        if (candidate != null) {
            // A successful availability check can supply the exact playlist for playback.
            if (reuse && saved != null && time - saved.fetched < 120_000L && saved.expiry > now() / 1000 + 60)
                return saved.playlist.also { Resolution.record(Resolution.Step.CACHE) }
            try {
                Resolution.record(Resolution.Step.DIRECT)
                return fetch(url, candidate, recent?.learned ?: time, generation)
            } catch (error: ProviderVerification) {
                throw error
            } catch (_: IOException) {
                Resolution.record(Resolution.Step.HTML_FALLBACK)
                // Re-read the original Watch page if an embed has moved or changed format.
            }
        }
        Resolution.discovery()
        val channel = fid.find(read(url, null))?.groupValues?.get(1) ?: throw IOException("Channel unavailable")
        return fetch(url, channel, elapsed(), generation)
    }

    private fun fetch(url: String, channel: String, learned: Long, generation: Long): String {
        Resolution.record(Resolution.Step.EMBED_HTML)
        val page = read("https://${URI(url).host}/uembed.php?v=$channel", url)
        // Read literal data only. Never evaluate site scripts.
        val data = literal.find(page)?.groupValues?.get(1) ?: throw IOException("Playlist unavailable")
        val playlist = try {
            val chars = JSONArray(data)
            (0 until chars.length()).joinToString("") { chars.getString(it) }
        } catch (_: org.json.JSONException) {
            throw IOException("Invalid playlist data")
        }
        if (!validSource(playlist) || !URI(playlist).path.endsWith(".m3u8"))
            throw IOException("Invalid playlist")
        val expiry = Uri.parse(playlist).getQueryParameter("expires")?.toLongOrNull() ?: 0L
        synchronized(this) {
            if (generation == revision) routes.put(url, Route(channel, learned, playlist, elapsed(), expiry))
        }
        return playlist
    }
}
