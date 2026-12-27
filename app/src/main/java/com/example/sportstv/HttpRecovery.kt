package com.example.sportstv

import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI

/** Shared policy for public GETs. Session requests must never be replayed here. */
internal object HttpRecovery {
    val redirects = setOf(301, 302, 303, 307, 308)

    fun redirectTarget(current: String, location: String?): String? = runCatching {
        if (location.isNullOrBlank()) return@runCatching null
        val from = URI(current)
        val target = from.resolve(location).normalize()
        target.takeIf {
            it.scheme.equals("https", true) && it.host != null && it.userInfo == null &&
                it.fragment == null && it != from
        }?.toString()
    }.getOrNull()

    fun sameOrigin(first: String, second: String): Boolean = runCatching {
        fun origin(value: String): Triple<String, String, Int> {
            val uri = URI(value)
            val scheme = uri.scheme.lowercase()
            return Triple(scheme, uri.host.lowercase(), if (uri.port == -1) 443 else uri.port)
        }
        origin(first) == origin(second)
    }.getOrDefault(false)

    fun <T> retry(
        pause: (Long) -> Unit = Thread::sleep,
        allowRedirects: Boolean = true,
        load: () -> T
    ): T {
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
                            !(allowRedirects && error.status in redirects)) throw error
                        error.retryAfter?.let {
                            PlaybackRecovery.retryDelay(it) ?: throw error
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
}
