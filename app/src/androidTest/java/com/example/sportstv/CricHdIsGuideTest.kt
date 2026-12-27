package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class CricHdIsGuideTest {
    @Test fun listsLiveAndUpcomingWithoutResultsOrDuplicates() {
        val html = """
            <li class="air is-air"><span class="air-what">2nd Test · Test Series</span>
            <a class="air-go" href="/test-series/a-vs-b" aria-label="Watch A v B">Watch</a></li>
            <li class="listing-row is-due" data-start="1800000000">
            <a class="listing-what" href="/test-series/c-vs-d">C v D</a>
            <span class="listing-note">1st ODI · One Day Series</span></li>
            <li class="listing-row is-final" data-start="1700000000">
            <a class="listing-what" href="/test-series/e-vs-f">E v F</a></li>
            <li class="listing-row is-due" data-start="1800000000">
            <a class="listing-what" href="/test-series/a-vs-b">A v B</a></li>
        """.trimIndent()
        val fixtures = CricHdIs.fixtures(html, 1700000000000L)
        assertEquals(listOf("A v B", "C v D"), fixtures.map { it.title })
        assertEquals(1800000000000L, fixtures.last().startMillis)
        assertEquals("One Day Series · CricHD.is", fixtures.last().league)
    }
}
