package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class DirectProviderTest {
    @Test fun specialistChannelsHaveNativeRoutesAndArtwork() {
        val providers = listOf(Provider.CORNHOLE, Provider.TG4, Provider.KABADDI, Provider.TVSBOWLING,
            Provider.PICKLEBALL, Provider.STRONGMAN, Provider.FREESPORTS, Provider.OCHO, Provider.ACCDN)
        for (provider in providers) {
            val channel = provider.channels.single()
            assertEquals(provider, Provider.forUrl(channel.url))
            assertEquals(channel.url, Sources.resolve(channel.url).url)
            assertNotNull(CardArt.brand(provider))
            assertNotNull(CardArt.sport(channel.sport))
        }
    }

    @Test fun footballTableAndPageFallback() {
        val row = """<a href="https://crichd.sbs/live/example/"><span class="ch-match-title">Team A vs Team B</span>"""
        var requests = 0
        assertEquals(1, Football.currentListings { url, parent ->
            requests++
            assertTrue(url.contains("action=ch_refresh_table"))
            assertEquals(Football.schedule, parent)
            row
        }.size)
        assertEquals(1, requests)
        assertEquals(1, Football.currentListings { url, _ -> if (url == Football.schedule) row else "" }.size)
        assertEquals("https://messi.damitv.st/c/012345abcd.m3u8",
            Football.directPlaylist("https://crichd.sbs/live/example/#012345abcd.m3u8"))
        assertNull(Football.directPlaylist("https://crichd.sbs/live/example/#../other.m3u8"))
    }

    @Test fun vivtopsSkipsHtmlForVerifiedSourceOnly() {
        val url = "https://vivtops.st/frame/espn-123?source=0"
        val direct = FootyPlayer.resolve(url, { _, _ -> error("Unexpected page lookup") }, refresh = false)
        assertEquals("https://hlslatest.universaltokenforall.st/live/espn-123/index.m3u8", direct.url)
        val player = "https://clapperlatest.universaltokenforall.st/frame/espn-123?source=0"
        val fallback = FootyPlayer.resolve(url, { address, _ ->
            if (address == url) """<iframe src="$player"></iframe>"""
            else """<script id="player-options">{"source":"https://hlslatest.universaltokenforall.st/changed.m3u8"}</script>"""
        }, refresh = true)
        assertTrue(fallback.url.endsWith("/changed.m3u8"))
    }

    @Test fun streamEcUsesRenewalAndFallsBackOnUnexpectedHost() {
        val input = "https://streamec.st/embed/ch2.php"
        val center = "https://embedcenter.st/embed/ch2.php"
        val player = "https://embedcenter.st/embed/hls_co.php?stream=example"
        val pages = mutableMapOf(
            input to """<iframe src="$center"></iframe>""",
            center to """<iframe src="$player"></iframe>""",
            "$player&grant=1" to """{"url":"https://edgestream3.pro/sh/access/test"}"""
        )
        fun resolve() = FootyPlayer.resolve(input, { url, _ -> pages.getValue(url) }, refresh = false)
        assertTrue(resolve().url.endsWith("/test"))
        pages["$player&grant=1"] = """{"url":"https://example.invalid/unrelated"}"""
        pages[player] = """const cdnUrl = "https://edgestream3.pro/sh/access/fallback";"""
        assertTrue(resolve().url.endsWith("/fallback"))
    }
}
