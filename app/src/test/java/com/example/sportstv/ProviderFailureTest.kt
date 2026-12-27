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

    @Test fun distinguishesHumanVerificationFromOrdinaryDenials() {
        assertTrue(isVerificationPage("<title>Just a moment...</title><script src='/challenge-platform/test'></script>"))
        assertFalse(isVerificationPage("<title>Access denied</title>"))
        assertFalse(isVerificationPage("<title>Live cricket</title>"))
        assertEquals("HTTP 403 · Browser verification required", ProviderVerification(403).failureDetail())
    }

    @Test fun completedLiveTvEventWithoutFeedsIsNotAFormatFailure() {
        val completed = """<script type="application/ld+json">
            {"@type":"BroadcastEvent","eventStatus":"https://schema.org/EventCompleted"}
            </script>"""
        assertTrue(LiveTv.hasCompletedEvent(completed))
        assertThrows(LiveTv.Ended::class.java) { LiveTv.parseFeeds(completed) }
        assertFalse(LiveTv.hasCompletedEvent(completed.replace("EventCompleted", "EventScheduled")))
        assertFalse(LiveTv.hasCompletedEvent("<p>EventCompleted</p>"))
        assertThrows(IllegalArgumentException::class.java) { LiveTv.parseFeeds("<p>Unexpected page</p>") }
    }
}
