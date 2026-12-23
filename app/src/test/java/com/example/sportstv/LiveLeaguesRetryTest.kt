package com.example.sportstv

import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.*
import org.junit.Test

class LiveLeaguesRetryTest {
    @Test fun recoversFromTransientFailures() {
        val waits = mutableListOf<Long>()
        val page = LiveLeagues.retryPage({ waits.add(it) }) {
            when (waits.size) {
                0 -> throw HttpFailure(302)
                1 -> throw SocketTimeoutException()
                2 -> throw HttpFailure(429, "2")
                else -> "guide"
            }
        }
        assertEquals("guide", page)
        assertEquals(listOf(200L, 400L, 2000L), waits)
    }

    @Test fun stopsAfterFiveAttemptsWithLastStatus() {
        var calls = 0
        val failure = assertThrows(HttpFailure::class.java) {
            LiveLeagues.retryPage({}) {
                calls++
                throw HttpFailure(if (calls < 5) 500 else 503)
            }
        }
        assertEquals(5, calls)
        assertEquals(503, failure.status)
    }

    @Test fun skipsPermanentErrorsAndLongDelays() {
        for (error in listOf(UnknownHostException(), HttpFailure(404), HttpFailure(503, "60"))) {
            val failure = runCatching { LiveLeagues.retryPage({ fail("Unexpected retry") }) { throw error } }
            assertSame(error, failure.exceptionOrNull())
        }
    }
}
