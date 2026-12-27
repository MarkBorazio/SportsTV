package com.example.sportstv

import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal object LiveLeagues {
    const val home = "https://liveleagues.st/"
    const val baseball = "https://mlbbox.me/"
    val sports = listOf("American Football", "Basketball", "Baseball", "Hockey", "Formula 1",
        "MotoGP", "MMA", "WWE", "Boxing", "Fighting", "Tennis", "Golf", "Football", "Rugby",
        "Aussie Rules", "Darts", "Volleyball", "Handball", "Horse Racing", "NASCAR",
        "Motorsports", "Cycling", "Snooker", "Others")
    private val cards = Regex("""<article\b[^>]*event-match-card[^>]*>(.*?)</article>""", RegexOption.DOT_MATCHES_ALL)
    private val match = Regex("""href="/([\w-]+/tag-[\w-]+-live)"""")
    private val title = Regex("""class="match-details">(.+?)</div>""", RegexOption.DOT_MATCHES_ALL)
    private val clock = Regex("""<time content="([^"]+)"""")
    private val mlbCard = Regex("""<a href="/([\w-]+/[\w-]+-stream)"[^>]*>.*?<h2[^>]*>(.*?)</h2>""", RegexOption.DOT_MATCHES_ALL)
    private val roots = setOf(home, baseball)
    fun owns(url: String) = roots.any { url.startsWith(it) }

    fun guideUrl(sport: String): String {
        require(sport in sports)
        return if (sport == "Baseball") baseball + "baseball-streams"
            else home + sport.lowercase().replace(' ', '-') + "-sports-stream"
    }

    fun current(sport: String): List<Fixture> {
        val url = guideUrl(sport)
        return fixtures(sport, request(url, if (sport == "Baseball") baseball else home))
    }

    fun fixtures(sport: String, html: String): List<Fixture> {
        if (sport == "Baseball") return mlbCard.findAll(html).map {
            Fixture(Guide.label(it.groupValues[2]), baseball + it.groupValues[1], sport, null, sport)
        }.distinctBy { it.url }.toList().checkedListing(html, "Upcoming Matches")
        require("data-schedule-layout" in html)
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mmZ", Locale.US).apply { isLenient = false }
        val listings = cards.findAll(html).mapNotNull {
            val card = it.value
            val path = match.find(card)?.groupValues?.get(1) ?: return@mapNotNull null
            val name = title.find(card)?.groupValues?.get(1) ?: return@mapNotNull null
            val time = clock.find(card)?.groupValues?.get(1)?.let { raw ->
                runCatching { format.parse(raw.replace(Regex(":(\\d\\d)$"), "$1"))?.time }.getOrNull()
                    ?: return@mapNotNull null
            }
            Fixture(Guide.label(name), home + path, sport, time, sport)
        }.distinctBy { it.url }.toList()
        require(listings.isNotEmpty() || !html.contains("event-match-card"))
        return listings
    }

    fun feeds(url: String, parent: String? = null): List<Channel> {
        require(owns(url))
        val root = if (url.startsWith(baseball)) baseball else home
        val referrer = parent?.takeIf { it.startsWith(root) } ?: root
        return options(url, request(url, referrer))
    }

    fun options(url: String, html: String): List<Channel> {
        val mlb = url.startsWith(baseball)
        val root = if (mlb) baseball else home
        val pathPattern = if (mlb) Regex("""/([\w-]+/[\w-]+/stream-\d+)""")
            else Regex("""/([\w-]+/[\w-]+-live-streaming)""")
        val paths = Markup.elements(html).mapNotNull { tag ->
            val address = if (mlb) tag.attrs["data-openuri"]
                else tag.attrs["href"]?.takeIf { tag.name == "a" && tag.hasClass("stream-link-item") }
            address?.let(pathPattern::matchEntire)?.groupValues?.get(1)?.let { root + it }
        }.distinct().toList()
        require(paths.any() || !html.contains(if (mlb) "data-openuri=" else "stream-link-item"))
        return paths.mapIndexed { index, path -> Channel("Broadcast ${index + 1}", path) }
            .checkedListing(html, if (mlb) "data-openuri" else "Stream Links")
    }

    class Offline : IOException()
    class Expired : IOException()
    private val hosts = setOf("dervlin.me", "ninguno.cc", "posamari.me", "lonpapil.eu", "fallafar.me", "rockyamz.shop")
    private val attributes = Regex("""data-([a-z-]+)="([\w.-]+)"""")
    private fun jsonAfter(text: String, key: String): JSONObject {
        val offset = text.indexOf(key)
        require(offset >= 0)
        return JSONTokener(text.substring(text.indexOf('{', offset + key.length))).nextValue() as JSONObject
    }

    fun resolve(url: String, retry: Boolean, parent: String? = null): Stream {
        require(owns(url))
        Resolution.record(if (retry) Resolution.Step.HTML_RETRY else Resolution.Step.INITIAL_HTML)
        val referrer = parent?.takeIf(::owns) ?: if (url.startsWith(baseball)) baseball else home
        val page = request(url, referrer)
        val tag = Regex("""<script[^>]+data-pldm=[^>]+>""").find(page)?.value
        if (tag == null && ("is-offline" in page || "openOffline" in page)) throw Offline()
        requireNotNull(tag)
        val fields = attributes.findAll(tag).associate { it.groupValues[1] to it.groupValues[2] }
        val host = fields.getValue("pldm")
        require(host in hosts)
        val origin = "https://$host"
        val config = jsonAfter(page, "const siteConfig")
        val payload = JSONObject().put("pid", fields.getValue("pid")).put("vimg", fields.getValue("play"))
            .put("player", fields.getValue("player")).put("csrf", config.getString("csrf"))
            .put("csrf_ip", config.getString("csrf_ip")).put("expires", config.getString("sec_expires"))
            .put("sec_hash", config.getString("sec_hash"))
        val encoded = Base64.encodeToString(payload.toString().toByteArray(), Base64.NO_WRAP)
        Resolution.record(Resolution.Step.EMBED_HTML)
        val embed = request("$origin/vimpl/${fields.getValue("gc")}", url,
            form = "payload=" + URLEncoder.encode(encoded, "UTF-8"))
        if ("is-offline" in embed || "openOffline" in embed) throw Offline()
        if ("window.STUDY_CONFIG" in embed) return study(origin, jsonAfter(embed, "window.STUDY_CONFIG"))
        return Session(origin, jsonAfter(embed, "window.SecKeyPlayerConfig[")).open()
    }

    // Supply the broadcaster's temporary ClearKey configuration to Android MediaDrm.
    // Never persist a licence or attach it to a media URL.
    internal fun study(origin: String, player: JSONObject): Stream {
        val source = player.getJSONObject("source")
        val url = listOf("dash", "hls").map { source.optString(it) }.first(::validSource)
        val drm = source.optJSONObject("drm")
        val response = drm?.takeIf { it.length() > 0 }?.let {
            val keys = it.getJSONArray("clearkey")
            val jwk = JSONArray()
            fun encoded(hex: String): String {
                require(hex.matches(Regex("[a-fA-F0-9]{32}")))
                val bytes = ByteArray(16) { index -> hex.substring(2 * index, 2 * index + 2).toInt(16).toByte() }
                return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            }
            for (index in 0 until keys.length()) {
                val pair = keys.getJSONObject(index)
                jwk.put(JSONObject().put("kty", "oct").put("kid", encoded(pair.getString("kid")))
                    .put("k", encoded(pair.getString("key"))))
            }
            JSONObject().put("keys", jwk).put("type", "temporary").toString().toByteArray()
        }
        return Stream(url, mapOf("Origin" to origin, "Referer" to "$origin/", "User-Agent" to agent),
            clearKeyResponse = response)
    }

    private fun decode(value: String) = String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8)

    private class Session(val origin: String, val config: JSONObject) {
        private var next = 0L
        private var state: JSONObject? = null
        @Synchronized fun renew() {
            if (SystemClock.elapsedRealtime() < next) return
            val previous = state
            val endpoint = decode(config.getString("secTokenUrl")).trimEnd('/')
            require(endpoint == "https://seckyes.cc")
            val api = Uri.parse("$endpoint/").buildUpon()
                .appendQueryParameter("scode", previous?.getString("scode") ?: config.getString("sCode"))
                .appendQueryParameter("stream", config.getString("strUnqId"))
                .appendQueryParameter("expires", previous?.getString("ts") ?: config.getString("expireTs"))
                .appendQueryParameter("u_id", previous?.getString("device_id") ?: config.getString("device_id"))
                .appendQueryParameter("session_id", previous?.getString("session_id") ?: config.getString("session_id"))
                .appendQueryParameter("host_id", previous?.optString("host_id") ?: config.getString("edgeHostId"))
            if (previous != null) api.appendQueryParameter("r", "1")
            val headers = mapOf("Accept" to config.getString("tokenValue_2"),
                "X-CSRF-Auth" to decode(config.getString("csrf_token")))
            val data = try {
                JSONObject(request(api.build().toString(), "$origin/", headers))
            } catch (e: org.json.JSONException) {
                throw IOException("Invalid broadcast session response", e)
            }
            if (!data.optBoolean("success") || data.optString("device_id").isBlank()) throw IOException("Broadcast session unavailable")
            state = data
            next = SystemClock.elapsedRealtime() + data.optLong("refresh_after", 300).coerceIn(1, 3600) * 1000
        }
        fun open(): Stream {
            val source = config.getString("urlSource")
            require(validSource(source) && Uri.parse(source).path?.endsWith("/manifest.ts") == true)
            renew()
            val media = Uri.parse(source).buildUpon().appendQueryParameter("u_id", state!!.getString("device_id"))
            return Stream(media.build().toString(), mapOf("Origin" to origin, "Referer" to "$origin/",
                "User-Agent" to agent), renew = ::renew)
        }
    }

    private const val agent = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Mobile Safari/537.36"
    private fun request(url: String, parent: String? = null, headers: Map<String, String> = emptyMap(),
                        form: String? = null): String {
        // Retry only the original public GET. Never follow a homepage redirect or replay a session.
        if (form != null) return fetch(url, parent, headers, form)
        // The session endpoint is a GET. Retry transient failures without following redirects.
        if (headers.isNotEmpty() && URL(url).let { it.protocol == "https" && it.host == "seckyes.cc" && it.port == -1 }) {
            return retryPage(allowRedirects = false) { fetch(url, parent, headers, form) }
        }
        if (headers.isNotEmpty() || !owns(url)) return fetch(url, parent, headers, form)
        return try {
            retryPage { fetch(url, parent, headers, form) }
        } catch (error: HttpFailure) {
            if (error.redirectedHome) throw Expired()
            throw error
        }
    }

    internal fun retryPage(pause: (Long) -> Unit = Thread::sleep, allowRedirects: Boolean = true, load: () -> String): String {
        val deadline = System.nanoTime() / 1_000_000 + 12_000
        var retries = 0
        while (true) {
            try {
                return load()
            } catch (error: IOException) {
                if (retries >= 4 || Thread.currentThread().isInterrupted) throw error
                val minimum = when (error) {
                    is HttpFailure -> {
                        if (error.status !in setOf(408, 429, 500, 502, 503, 504) &&
                            !(allowRedirects && error.status == 302)) throw error
                        // Leave long or date-based Retry-After values for a later manual refresh.
                        error.retryAfter?.let { value ->
                            val seconds = value.trim().toLongOrNull()?.takeIf { it in 0L..12L } ?: throw error
                            seconds * 1000
                        } ?: 0L
                    }
                    is SocketTimeoutException, is SocketException, is EOFException -> 0L
                    else -> throw error
                }
                val delay = maxOf(minimum, 200L shl retries)
                if (System.nanoTime() / 1_000_000 + delay >= deadline) throw error
                pause(delay)
                retries++
            }
        }
    }

    /** Only public, same-origin page redirects may be followed. */
    internal fun redirectTarget(current: String, location: String?): String? = runCatching {
        if (location.isNullOrBlank()) return@runCatching null
        val from = URI(current)
        val target = from.resolve(location).normalize()
        target.takeIf {
            it.scheme == "https" && it.rawAuthority == from.rawAuthority && it.userInfo == null &&
                it.fragment == null && owns(it.toString()) && it.path.isNotEmpty() && it.path != "/" &&
                it != from
        }?.toString()
    }.getOrNull()

    private fun redirectsHome(current: String, location: String?): Boolean = runCatching {
        if (location.isNullOrBlank()) return@runCatching false
        val from = URI(current)
        val target = from.resolve(location).normalize()
        from.path != "/" && target.scheme == "https" && target.rawAuthority == from.rawAuthority &&
            target.path == "/"
    }.getOrDefault(false)

    private fun fetch(url: String, parent: String?, headers: Map<String, String>, form: String?): String {
        var current = url
        var redirects = 0
        while (true) {
            val connection = URL(current).openConnection() as HttpsURLConnection
            try {
                connection.connectTimeout = 8000
                connection.readTimeout = 10000
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", agent)
                parent?.let {
                    connection.setRequestProperty("Referer", it)
                    if (form != null || headers.isNotEmpty()) connection.setRequestProperty("Origin", "https://" + URL(it).host)
                }
                headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
                if (form != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    connection.outputStream.use { it.write(form.toByteArray()) }
                }
                val status = connection.responseCode
                if (status != 200) {
                    val location = connection.getHeaderField("Location")
                    val publicGet = form == null && headers.isEmpty() && owns(current)
                    if (publicGet && status in setOf(301, 302, 303, 307, 308) && redirects < 3) {
                        val target = redirectTarget(current, location)
                        if (target != null) {
                            current = target
                            redirects++
                            continue
                        }
                    }
                    throw HttpFailure(status, connection.getHeaderField("Retry-After"),
                        publicGet && status in setOf(301, 302, 303, 307, 308) && redirectsHome(current, location))
                }
                return connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
