package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class SharedGuidesTest {
    @Test fun parsesJustinAndMainListings() {
        val justin = """<a class="jt-programrow vi-sch-item" href="/a-league/stream/city-vs-united"
            data-league="Australia A League"><time datetime="2026-12-27T09:00+00:00">09:00</time>
            <strong>City vs United</strong><span class="jt-context"><span>Football</span></span></a>"""
        val game = SharedGuides.JUSTIN.fixtures("Football", justin).single()
        assertEquals("City vs United", game.title)
        assertEquals(1798362000000L, game.startMillis)
        assertTrue(SharedGuides.JUSTIN.owns(game.url))
        val main = """<a href="/soccer/stream/city-vs-united/live" class="event-list-item event-card"
            data-sport="Soccer" data-search="City vs United"><time content="2026-12-27T09:00+00:00">09:00</time>
            <span class="event-league">Soccer - A League</span></a>"""
        assertEquals(game.startMillis, SharedGuides.MAIN.fixtures("Football", main).single().startMillis)
    }

    @Test fun parsesVipLeagueAndLeagueSt() {
        val vip = """<a class="vp-game" href="/stream/epl/city-vs-united" data-sport="Football" data-league="EPL">
            <time datetime="2026-12-27T09:00+00:00">09:00</time><span class="vip-match">City vs United</span></a>"""
        assertEquals(1798362000000L, VipLeague.fixtures("Football", vip).single().startMillis)
        val league = """window.matches = JSON.parse(`[{"slug":"city-vs-united","matchstr":"City vs United",
            "league":"EPL","startTimestamp":1798362000000,"duration":120,
            "channels":[{"name":"Sky Sports","language":"GB","number":6,"links":["https://vertex.st/ch?id=6"]}]}]`)"""
        val fixture = LeagueSt.fixtures("Football", league).single()
        assertEquals("Sky Sports · GB", LeagueSt.feeds(fixture.url, league).single().name)
        assertEquals(1798369200000L, fixture.endMillis)
    }

    @Test fun leagueResolverUsesFreshConfigurationAndAlternateMirror() {
        val stream = LeagueSt.resolve("https://vertex.st/ch?id=6", { url, _ ->
            when {
                url.startsWith("https://vertex.st/") -> throw java.io.IOException()
                url.startsWith("https://nexa.st/") -> """{"url":"https://matchli.st/watch"}"""
                else -> """window.PP_CLAPPR_CONFIG={"src":"https://hls.lshls.st/secure_hls.php?path=x\u0026e=1"}"""
            }
        }, false)
        assertTrue(stream.hls)
        assertTrue(stream.url.endsWith("?path=x&e=1"))
    }
}
