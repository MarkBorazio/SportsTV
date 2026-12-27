package com.example.sportstv

/** Shared limits for media loads and reopening a selected stream. */
internal object PlaybackRecovery {
    fun retryDelay(retryAfter: String?): Long? {
        if (retryAfter == null) return 0
        val seconds = retryAfter.trim().toLongOrNull()?.takeIf { it in 0L..12L } ?: return null
        return seconds * 1000
    }

    fun refreshableStatus(status: Int?) = status in setOf(301, 302, 303, 307, 308, 401, 403, 404, 408, 410, 429, 500, 502, 503, 504)

    fun loadDelay(status: Int, retryAfter: String?, errorCount: Int): Long? {
        if (errorCount !in 1..3 || !refreshableStatus(status) || status in setOf(401, 403)) return null
        val minimum = retryDelay(retryAfter) ?: return null
        return maxOf(minimum, 250L shl (errorCount - 1))
    }
}
