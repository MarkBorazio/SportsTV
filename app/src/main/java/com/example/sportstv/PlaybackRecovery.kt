package com.example.sportstv

/** A refreshed resolver may issue a new media URL. Limit this to one attempt per selection. */
internal object PlaybackRecovery {
    fun retryDelay(retryAfter: String?): Long? {
        if (retryAfter == null) return 0
        val seconds = retryAfter.trim().toLongOrNull()?.takeIf { it in 0L..12L } ?: return null
        return seconds * 1000
    }

    fun refreshableStatus(status: Int?) = status in setOf(301, 302, 307, 308, 401, 403, 404, 408, 410, 429, 500, 502, 503, 504)
}
