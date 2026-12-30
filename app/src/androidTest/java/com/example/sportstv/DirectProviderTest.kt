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

    @Test fun additionalBroadcastersHaveNativeRoutesAndArtwork() {
        val providers = listOf(Provider.ATG, Provider.FITE, Provider.FOXNEWS, Provider.GLORY,
            Provider.PGATOUR, Provider.RACERSELECT, Provider.SPORTSFIRST, Provider.SPORTSGRID,
            Provider.TRACESPORT, Provider.TSNOCHO, Provider.UNBEATEN)
        for (provider in providers) {
            val channel = provider.channels.single()
            assertEquals(provider, Provider.forUrl(channel.url))
            assertEquals(channel.url, Sources.resolve(channel.url).url)
            assertNotNull(CardArt.brand(provider))
            assertNotNull(CardArt.sport(channel.sport))
        }
    }

    @Test fun classicSportsChannelsHaveNativeRoutesAndArtwork() {
        val providers = listOf(Provider.TVSCLASSIC, Provider.TVSBOXING, Provider.TVSTURBO,
            Provider.TVSWOMEN, Provider.AFLSEVEN, Provider.RUGBYPASS, Provider.NBACHANNEL,
            Provider.NFLCHANNEL, Provider.TOPRANK, Provider.GOLAZO, Provider.UEFACL)
        for (provider in providers) {
            val channel = provider.channels.single()
            assertEquals(provider, Provider.forUrl(channel.url))
            assertEquals(channel.url, Sources.resolve(channel.url).url)
            assertNotNull(CardArt.brand(provider))
            assertNotNull(CardArt.sport(channel.sport))
            assertTrue(channel.url.startsWith("https://"))
        }
    }

    @Test fun singleChannelProvidersCanOpenPlaybackDirectly() {
        assertEquals(Provider.WPT.channels.single(), Provider.WPT.singleChannel)
        assertNull(Provider.FOOTY.singleChannel)
        assertNull(Provider.CRICHD.singleChannel)
        Provider.entries.filter { it.singleChannel != null }.forEach {
            assertTrue(it.sports.isEmpty())
            assertEquals(it, Provider.forUrl(requireNotNull(it.singleChannel).url))
        }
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
