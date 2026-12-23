package com.example.sportstv

import java.io.IOException
import java.net.UnknownHostException
import org.junit.Assert.*
import org.junit.Test

class ProviderFailureTest {
    @Test fun reportsOnlySafeDetails() {
        assertEquals("HTTP 500", IOException("private URL", HttpFailure(500)).failureDetail())
        assertNull(IOException("private URL").failureDetail())
        assertFalse(UnknownHostException("private host").formatFailure())
    }

    @Test fun detectsBrokenScheduleButAllowsEmptyDays() {
        val empty = "<section data-schedule-layout>No matches</section>"
        assertTrue(LiveLeagues.fixtures("Football", empty).isEmpty())
        val broken = runCatching { LiveLeagues.fixtures("Football", "<section data-schedule-layout><article class='event-match-card'></article></section>") }
        assertTrue(broken.exceptionOrNull()!!.formatFailure())
    }

    @Test fun detectsUnrecognizedBroadcastLinks() {
        val broken = runCatching { LiveLeagues.options(LiveLeagues.home, "Stream Links <a class='stream-link-item'>") }
        assertTrue(broken.exceptionOrNull()!!.formatFailure())
    }
}
