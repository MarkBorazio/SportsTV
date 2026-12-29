package com.example.sportstv

import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.URI
import java.net.URLEncoder

/** Keep temporary player sessions in memory, keyed by the complete Watch URL. */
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
        val listing = channelFor(url)
        val stream = routes.stream(url, listing == null || Availability.status(listing) == Availability.Status.LIVE,
            if (refresh) null else Catalog.embed(url), preferAlternate = refresh)
        return stream.copy(videoOnly = listing?.videoOnly == true)
    }
}

internal class PlayszaRoutes(
    private val read: (String, String?) -> String = { url, parent -> Sources.read(url, parent, null, Sources.browserAgent) },
    private val elapsed: () -> Long = SystemClock::elapsedRealtime,
    private val now: () -> Long = System::currentTimeMillis,
    private val post: (String, String, String) -> String = Sources::postForm
) {
    private class Route(val channel: String, val learned: Long, val stream: Stream, val fetched: Long, val expiry: Long)
    private val routes = android.util.LruCache<String, Route>(128)
    private var revision = 0L
    private val fid = Regex("""\bfid\s*=\s*["']([\w-]+)["']""")
    private val literal = Regex("""return\s*\(\s*(\[[^]]+])\.join\(""")
    private val config = Regex("""JSON\.parse\(atob\('([A-Za-z0-9+/=]+)'\)\)""")

    @Synchronized fun invalidate(url: String?) {
        revision++
        if (url == null) routes.evictAll() else routes.remove(url)
    }

    fun stream(url: String, reuse: Boolean, embed: String? = null, preferAlternate: Boolean = false): Stream {
        val (generation, saved) = synchronized(this) { revision to routes.get(url) }
        val time = elapsed()
        val recent = saved?.takeIf { time - it.learned < 900_000L }
        val candidate = recent?.channel ?: embed
        if (candidate != null) {
            if (reuse && saved != null && time - saved.fetched < 120_000L && saved.expiry > now() / 1000 + 60)
                return saved.stream.also { Resolution.record(Resolution.Step.CACHE) }
            try {
                Resolution.record(Resolution.Step.DIRECT)
                return fetch(url, candidate, recent?.learned ?: time, generation, preferAlternate)
            } catch (error: ProviderVerification) {
                throw error
            } catch (_: IOException) {
                Resolution.record(Resolution.Step.HTML_FALLBACK)
            }
        }
        Resolution.discovery()
        val channel = fid.find(read(url, null))?.groupValues?.get(1) ?: throw IOException("Channel unavailable")
        return fetch(url, channel, elapsed(), generation, preferAlternate)
    }

    private fun fetch(url: String, channel: String, learned: Long, generation: Long, preferAlternate: Boolean): Stream {
        require(channel.matches(Regex("[A-Za-z0-9_-]+")))
        val host = URI(url).host
        require(host == "playsza.st" || host == "playsza.ru")
        val site = "https://$host"
        val endpoint = if (host == "playsza.st") "dembed" else "embedz"
        Resolution.record(Resolution.Step.EMBED_HTML)
        val page = try {
            read("$site/$endpoint.php?v=$channel", url)
        } catch (error: ProviderVerification) {
            throw error
        } catch (error: HttpFailure) {
            if (error.status != 404) throw error
            read("$site/uembed.php?v=$channel", url)
        }
        val headers = mapOf("Referer" to "$site/", "Origin" to site, "User-Agent" to Sources.browserAgent)
        val stream = config.find(page)?.let { match ->
            val data = try { JSONObject(decode(match.groupValues[1])) }
            catch (error: Exception) { throw IOException("Invalid player configuration", error) }
            val target = data.optString("url")
            val token = data.optString("token")
            if (target != "/main/" || token.isBlank() || token.length > 2048)
                throw IOException("Invalid player session")
            val session = PlayerSession("$site$target", "$site/$endpoint.php?v=$channel", token, elapsed, post, preferAlternate)
            val media = session.manifest()
            Stream(media, headers, hls = true, refreshManifest = session::manifest)
        } ?: run {
            val data = literal.find(page)?.groupValues?.get(1) ?: throw IOException("Playlist unavailable")
            val playlist = try {
                val chars = JSONArray(data)
                (0 until chars.length()).joinToString("") { chars.getString(it) }
            } catch (error: org.json.JSONException) {
                throw IOException("Invalid playlist data", error)
            }
            if (!validSource(playlist) || !URI(playlist).path.endsWith(".m3u8"))
                throw IOException("Invalid playlist")
            Stream(playlist, headers)
        }
        val expiry = Uri.parse(stream.url).getQueryParameter("expires")?.toLongOrNull() ?: 0L
        synchronized(this) {
            if (generation == revision) routes.put(url, Route(channel, learned, stream, elapsed(), expiry))
        }
        return stream
    }

    private class PlayerSession(
        private val endpoint: String, private val parent: String, private val token: String,
        private val elapsed: () -> Long, private val post: (String, String, String) -> String,
        private val preferAlternate: Boolean
    ) {
        private var source: String? = null
        private var next = 0L

        @Synchronized fun manifest(): String {
            val time = elapsed()
            source?.takeIf { time < next }?.let { return it }
            val body = post(endpoint, parent, "token=" + URLEncoder.encode(token, "UTF-8"))
            val response = unpack(body) as? JSONObject ?: throw IOException("Invalid session response")
            if (response.optBoolean("ended")) throw LiveLeagues.Offline()
            val qualities = unpack(response.opt("qualities")) as? JSONArray
                ?: throw IOException("No broadcast qualities")
            val entries = (0 until qualities.length()).mapNotNull { qualities.optJSONObject(it) }
            val quality = entries.firstOrNull { it.optBoolean("default") } ?: entries.firstOrNull()
                ?: throw IOException("No broadcast quality")
            val raw = quality.opt("src")
            val sources = if (raw is JSONArray) (0 until raw.length()).map { raw.optString(it) } else listOf(raw.toString())
            val supported = sources.mapNotNull { value ->
                val decoded = if (validSource(value)) value else runCatching { decode(value) }.getOrNull()
                decoded?.takeIf {
                    validSource(it) && URI(it).host.matches(Regex("mz[0-9]{2}\\.bhalocast\\.com")) &&
                        URI(it).path.matches(Regex("/hls/[A-Za-z0-9_-]+\\.m3u8"))
                }
            }
            val media = (if (preferAlternate) supported.getOrNull(1) else null) ?: supported.firstOrNull()
                ?: throw IOException("No supported broadcast")
            val ttl = minOf(response.optLong("ttl", 60), response.optLong("left", 60)).coerceIn(1, 3600)
            source = media
            next = time + (ttl * 800).coerceAtLeast(1000)
            return media
        }
    }

    companion object {
        private fun decode(value: String): String =
            String(Base64.decode(value, Base64.DEFAULT or Base64.URL_SAFE), Charsets.UTF_8)

        private fun unpack(value: Any?): Any? {
            var current = value
            repeat(5) {
                val text = current as? String ?: return current
                val parsed = runCatching { JSONTokener(text.trim()).nextValue() }.getOrNull()
                current = if (parsed is JSONObject || parsed is JSONArray || parsed is String && parsed != text.trim())
                    parsed else runCatching { decode(text.trim()) }.getOrNull() ?: return null
            }
            return current
        }
    }
}
