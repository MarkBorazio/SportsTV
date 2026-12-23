package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class LiveLeaguesTest {
    @Test fun guide() {
        val card = """<article class="event-match-card"><a href="/afl/tag-game-live"><time content="2026-12-22T13:00+00:00">13:00</time><div class="match-details">A &amp; B</div></a></article>"""
        val page = "data-schedule-layout" + card + card + card.replace("tag-game", "tag-tv").replace(Regex("<time.*?</time>"), "")
        val items = LiveLeagues.fixtures("Aussie Rules", page)
        assertEquals(2, items.size)
        assertEquals("A & B", items.first().title)
        assertEquals(Guide.instant("2026-12-22T13:00:00Z"), items.first().startMillis)
        assertNull(items.last().startMillis)
        assertTrue(LiveLeagues.fixtures("Golf", "data-schedule-layout").isEmpty())
        assertThrows(IllegalArgumentException::class.java) { LiveLeagues.fixtures("Golf", "<html>") }
    }

    @Test fun baseballAndLivePlayer() {
        val page = """<a href="/mlb/mlb-network-stream"><div><h2>MLB Network</h2></div></a>"""
        val fixture = LiveLeagues.fixtures("Baseball", page).single()
        assertEquals("MLB Network", fixture.title)
        assertEquals(Provider.LIVELEAGUES, Provider.forUrl(fixture.url))
        assertEquals(24, Provider.LIVELEAGUES.sports.distinct().size)
        val data = org.json.JSONObject("""{"source":{"dash":"https://example.org/live.mpd"}}""")
        val stream = LiveLeagues.study("https://example.org", data)
        assertEquals("https://example.org/live.mpd", stream.url)
        assertNull(stream.clearKeyResponse)
        assertThrows(NoSuchElementException::class.java) {
            LiveLeagues.study("https://example.org", org.json.JSONObject("""{"source":{"hls":"http://example.org/"}}"""))
        }
    }

    @Test fun servers() {
        val link = """<a href="/afl/game-1-live-streaming" class="stream-link-item">"""
        val feeds = LiveLeagues.options(LiveLeagues.home, link + link + link.replace("-1-", "-2-"))
        assertEquals(2, feeds.size)
        assertEquals(Provider.LIVELEAGUES, Provider.forUrl(feeds.first().url))
        val baseball = LiveLeagues.options(LiveLeagues.baseball, """<button data-openuri="/game/mlb/stream-1">""")
        assertEquals(Provider.LIVELEAGUES, Provider.forUrl(baseball.single().url))
        assertNull(Provider.forUrl("https://mlbbox.me.example/"))
    }
}
