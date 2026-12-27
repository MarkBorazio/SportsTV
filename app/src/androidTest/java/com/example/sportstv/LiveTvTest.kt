package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class LiveTvTest {
    @Test fun cricketListingExcludesOtherLiveSports() {
        val html = """
            UTC +1 <span class="date">Today (27 December, Sunday)</span>
            <table><tr><td><img alt="Cricket. ODI"></td><td>
            <a href="/enx/eventinfo/816016099_south_africa_england/">South Africa &ndash; England</a>
            <span class="evdesc">9:00 (ODI)</span></td></tr></table>
            <table><tr><td><img alt="Football. EPL"></td><td>
            <a href="/enx/eventinfo/123456789_team_a/">Team A</a>
            <span class="evdesc">9:00 (EPL)</span></td></tr></table>
        """.trimIndent()
        val results = LiveTv.listings("Cricket", html)
        assertEquals(1, results.size)
        assertEquals("Cricket", results.single().sport)
        assertTrue(results.single().url.contains("south_africa_england"))
    }

    @Test fun parsesFootballAndBroadcasts() {
        val html = """Your current time zone: 10:50 (UTC +1)
            <span class="date">Today (27 December, Sunday)</span>
            <table><tr><td><img alt="Football. Australia. A-League"></td><td>
            <a class="live" href="/enx/eventinfo/779287636_adelaide_united/">Adelaide &ndash; Mariners</a>
            <span class="evdesc">10:00 (Australia. A-League)</span></td></tr></table>"""
        val game = LiveTv.listings("Football", html, 1798372800000L).single()
        assertEquals("Australia. A-League · LiveTV", game.league)
        assertEquals(1798362000000L, game.startMillis)
        val upcoming = """Your current time zone: 10:50 (UTC +1)
            <span class="date">Today (27 December, Sunday)</span>
            <table><tr><td><img alt="Australia. A-League"></td><td>
            <a href="/enx/eventinfo/779287636_adelaide_united/">Adelaide &ndash; Mariners</a>
            <span class="evdesc">28 December at 9:00 <br> (Australia. A-League)</span></td></tr></table>"""
        val next = LiveTv.listings("Football", upcoming, 1798372800000L).single()
        assertEquals(1798444800000L, next.startMillis)
        assertEquals("Australia. A-League · LiveTV", next.league)
        val path = "/webplayer2.php?t=tvope&c=269484&lang=en&eid=779287636&lid=3093257&ci=150&si=1"
        val escaped = path.replace("&", "&amp;")
        val feeds = LiveTv.parseFeeds("""<tr><td><a href="$escaped">Play</a></td>
            <td class="lnktyt"><span>TVope</span></td></tr>""")
        assertEquals("https://livetv.sx$path", feeds.single().url)
        assertEquals("TVope · 1", feeds.single().name)
        assertTrue(LiveTv.owns(feeds.single().url))
        assertFalse(LiveTv.owns("https://livetv.sx.evil.example$path"))
    }
}
