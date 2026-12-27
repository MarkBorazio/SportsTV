package com.example.sportstv

import java.net.SocketTimeoutException
import org.junit.Assert.*
import org.junit.Test

class HttpRecoveryTest {
    @Test fun resolvesSecureRedirectsAndTracksOrigins() {
        val page = "https://example.org/a/page"
        assertEquals("https://example.org/b", HttpRecovery.redirectTarget(page, "/b"))
        assertEquals("https://cdn.example.org/video", HttpRecovery.redirectTarget(page, "//cdn.example.org/video"))
        assertTrue(HttpRecovery.sameOrigin(page, "https://example.org:443/b"))
        assertFalse(HttpRecovery.sameOrigin(page, "https://cdn.example.org/b"))
        for (location in listOf(null, "", page, "http://example.org/b", "https://user@example.org/b", "#fragment")) {
            assertNull(HttpRecovery.redirectTarget(page, location))
        }
    }

    @Test fun limitsMediaLoadRetries() {
        assertEquals(250L, PlaybackRecovery.loadDelay(302, null, 1))
        assertEquals(2000L, PlaybackRecovery.loadDelay(429, "2", 2))
        assertNull(PlaybackRecovery.loadDelay(503, "60", 1))
        assertNull(PlaybackRecovery.loadDelay(503, null, 4))
        assertNull(PlaybackRecovery.loadDelay(403, null, 1))
        assertNull(PlaybackRecovery.loadDelay(400, null, 1))
    }

    @Test fun retriesTransientFailuresAndHonorsLimits() {
        val waits = mutableListOf<Long>()
        val result = HttpRecovery.retry({ waits.add(it) }) {
            when (waits.size) {
                0 -> throw HttpFailure(302)
                1 -> throw SocketTimeoutException()
                2 -> throw HttpFailure(503, "2")
                else -> "ok"
            }
        }
        assertEquals("ok", result)
        assertEquals(listOf(200L, 400L, 2000L), waits)
        for (failure in listOf(HttpFailure(400), HttpFailure(503, "60"))) {
            val caught = runCatching { HttpRecovery.retry({ fail("Unexpected retry") }) { throw failure } }
            assertSame(failure, caught.exceptionOrNull())
        }
    }
}
