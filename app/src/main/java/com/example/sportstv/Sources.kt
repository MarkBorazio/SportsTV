package com.example.sportstv

import java.net.URI
import java.net.URL
import javax.net.ssl.HttpsURLConnection

fun validSource(url: String) = runCatching {
    val uri = URI(url)
    uri.scheme.equals("https", true) && uri.host != null && uri.userInfo == null
}.getOrDefault(false)

data class Stream(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val videoOnly: Boolean = false,
    val pngSegments: Boolean = false,
    val segmentList: Boolean = false,
    val renew: (() -> Unit)? = null,
    val clearKeyResponse: ByteArray? = null,
    val hls: Boolean = false,
    val refreshManifest: (() -> String)? = null
)

object Sources {
    internal const val browserAgent = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Mobile Safari/537.36"

    fun isStreamerPlaylist(url: String): Boolean {
        val uri = URI(url)
        return uri.host?.endsWith(".indianservers.st") == true && uri.path.endsWith(".m3u8")
    }

    fun resolve(url: String, refresh: Boolean = false, parent: String? = null): Stream {
        require(validSource(url))
        val provider = Provider.forUrl(url)
        if (provider == Provider.LIVELEAGUES) return LiveLeagues.resolve(url, refresh, parent)
        if (FootyPlayer.supports(url)) return FootyPlayer.resolve(url, refresh = refresh)
        if (provider?.player == null && provider !in setOf(Provider.CRICHDIS, Provider.LIVETV, Provider.LEAGUEST, Provider.JUSTIN, Provider.MAINSPORTS, Provider.VIPLEAGUE, Provider.LIVELEAGUES)) Resolution.record(Resolution.Step.DIRECT)
        if (isStreamerPlaylist(url)) {
            return Stream(url, mapOf("Origin" to "https://streamer.st"), pngSegments = true)
        }
        return provider?.resolve(url, refresh) ?: Stream(url)
    }

    internal fun readPage(url: String, parent: String? = null): String = read(url, parent, null)

    // Session POSTs never follow redirects or replay a token.
    internal fun postForm(url: String, parent: String, form: String): String {
        require(validSource(url) && HttpRecovery.sameOrigin(url, parent))
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("User-Agent", browserAgent)
            connection.setRequestProperty("Referer", parent)
            connection.setRequestProperty("Origin", "https://" + URI(url).rawAuthority)
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
            connection.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                if (connection.getHeaderField("cf-mitigated").equals("challenge", true))
                    throw ProviderVerification(status)
                throw HttpFailure(status)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            if (isVerificationPage(body)) throw ProviderVerification(status)
            return body
        } finally {
            connection.disconnect()
        }
    }

    internal fun read(url: String, parent: String?, accept: String?, userAgent: String? = null): String {
        require(validSource(url))
        // An Accept value can contain a provider policy. Never forward it to a redirect.
        return HttpRecovery.retry(allowRedirects = accept == null) {
            var current = url
            var referrer = parent
            val visited = mutableSetOf<String>()
            while (true) {
                if (!visited.add(current)) throw HttpFailure(302)
                val connection = URL(current).openConnection() as HttpsURLConnection
                try {
                    connection.connectTimeout = 8000
                    connection.readTimeout = 10000
                    connection.useCaches = false
                    connection.instanceFollowRedirects = false
                    accept?.let { connection.setRequestProperty("Accept", it) }
                    userAgent?.let { connection.setRequestProperty("User-Agent", it) }
                    referrer?.let { connection.setRequestProperty("Referer", it) }
                    val status = connection.responseCode
                    if (status in HttpRecovery.redirects && accept == null && visited.size <= 5) {
                        val target = HttpRecovery.redirectTarget(current, connection.getHeaderField("Location"))
                        if (target != null) {
                            if (!HttpRecovery.sameOrigin(current, target)) referrer = null
                            current = target
                            continue
                        }
                    }
                    if (status !in 200..299) {
                        if (status in setOf(403, 503)) {
                            val challenged = connection.getHeaderField("cf-mitigated").equals("challenge", true) ||
                                connection.errorStream?.bufferedReader()?.use { reader ->
                                    val buffer = CharArray(8192)
                                    val count = reader.read(buffer)
                                    count > 0 && isVerificationPage(String(buffer, 0, count))
                                } == true
                            if (challenged) throw ProviderVerification(status)
                        }
                        throw HttpFailure(status, connection.getHeaderField("Retry-After"))
                    }
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    if (isVerificationPage(body)) throw ProviderVerification(status)
                    return@retry body
                } finally {
                    connection.disconnect()
                }
            }
            @Suppress("UNREACHABLE_CODE")
            error("Unreachable")
        }
    }
}
