package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class LiveLeaguesRedirectTest {
    private val page = "https://liveleagues.st/league/game-1-live-streaming"

    @Test fun followsOnlySameOriginProviderPages() {
        assertEquals("https://liveleagues.st/league/game-2-live-streaming",
            LiveLeagues.redirectTarget(page, "game-2-live-streaming"))
        assertEquals("https://liveleagues.st/league/canonical",
            LiveLeagues.redirectTarget(page, "/league/canonical"))
        for (location in listOf("/", "https://other.example/path", "//other.example/path",
            "http://liveleagues.st/path", "https://liveleagues.st.evil.example/path",
            "https://user@liveleagues.st/path", page, "#fragment")) {
            assertNull(location, LiveLeagues.redirectTarget(page, location))
        }
    }

    @Test fun neverRetriesSessionRedirects() {
        val failure = HttpFailure(302)
        val result = runCatching {
            LiveLeagues.retryPage({ fail("Unexpected retry") }, allowRedirects = false) { throw failure }
        }
        assertSame(failure, result.exceptionOrNull())
    }

    @Test fun keepsRetryAfterBounded() {
        assertEquals(2000L, PlaybackRecovery.retryDelay("2"))
        assertEquals(0L, PlaybackRecovery.retryDelay(null))
        assertNull(PlaybackRecovery.retryDelay("60"))
        assertNull(PlaybackRecovery.retryDelay("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertTrue(PlaybackRecovery.refreshableStatus(404))
        assertTrue(PlaybackRecovery.refreshableStatus(503))
        assertFalse(PlaybackRecovery.refreshableStatus(400))
    }
}
