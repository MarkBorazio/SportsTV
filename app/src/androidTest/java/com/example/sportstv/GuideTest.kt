package com.example.sportstv

import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class GuideTest {
    @androidx.media3.common.util.UnstableApi
    @Test fun sbsSegmentRoundTrip() {
        val media = ByteArray(188 * 5) { if (it % 188 == 0) 71 else 0 }
        val rgb = java.io.ByteArrayOutputStream()
        rgb.write(ByteArray(12))
        java.util.zip.GZIPOutputStream(rgb).use { it.write(media) }
        val bytes = rgb.toByteArray().copyOf(192)
        val pixels = IntArray(64) { i ->
            fun component(n: Int) = bytes[i * 3 + n].toInt() and 255
            android.graphics.Color.rgb(component(0), component(1), component(2))
        }
        val png = java.io.ByteArrayOutputStream()
        val image = android.graphics.Bitmap.createBitmap(pixels, 8, 8, android.graphics.Bitmap.Config.ARGB_8888)
        image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, png)
        image.recycle()
        assertArrayEquals(media, PngSegmentDataSource.unpack(png.toByteArray().inputStream()).use { it.readBytes() })
        assertArrayEquals(media, PngSegmentDataSource.unpack(media.inputStream()).use { it.readBytes() })
    }

    @androidx.media3.common.util.UnstableApi
    @Test fun streamerPackets() {
        val media = ByteArray(188 * 3) { if (it % 188 == 0) 71 else 0 }
        val image = java.nio.ByteBuffer.allocate(63 + media.size + 12).apply {
            putLong(0x89504E470D0A1A0AuL.toLong())
            putInt(16, 1)
            putInt(20, 1)
            putInt(33, 18)
            putInt(37, 0x49444154)
            position(63)
            put(media)
            putLong(0x49454e44L)
        }.array()
        fun decode() = PngSegmentDataSource.unpack(image.inputStream()).use { it.readBytes() }
        assertArrayEquals(media, decode())
        image[63 + 188] = 0
        assertThrows(java.io.IOException::class.java) { decode() }
        val playlist = "https://live.indianservers.st/index.m3u8"
        assertEquals(listOf(playlist), FootyStreams.nativeLinks("""<source src="$playlist">"""))
        assertTrue(Sources.resolve(playlist).pngSegments)
        assertFalse(Sources.resolve("https://otherindianservers.st/index.m3u8").pngSegments)
    }

    @Test fun sbsRefreshReplacesExpiredParameters() {
        val session = org.json.JSONObject().put("tk", "a+b").put("e", 42)
        val url = Football.playbackUrl("https://example.org/game.m3u8?ct=old&e=1", session)
        assertEquals("https://example.org/game.m3u8?ct=a%2Bb&e=42", url)
    }

    @Test fun providersAgreeOnInstant() {
        val cricket = """<a href="https://crichd.mobile/game" itemprop="url"><h2>A &amp; B</h2></a>
            <span data-countdown='2026/12/21 08:00:55 +00'></span>Tomorrow&nbsp;<span class="dt">08:00</span>"""
        val go = """<a href="/events/game"><span class="item-name">A vs B</span>
            <span data-countdown="2026-12-21T08:00:00Z"></span></a>"""
        val football = """<a href="https://crichd.sbs/live/game/"><span class="ch-match-title">A vs B</span></a>
            <small data-ts="1797840000"></small>"""
        val basketball = """<a href="https://www.footystreams.pk/events/game">
            <div data-start="2026-12-21T08:00:00.000Z"></div>
            <div><img src="a">A</div><div><img src="b">B</div></a>"""
        val game = Guide.cricket(cricket).single()
        assertEquals("A & B", game.title)
        val nba = Guide.footy(basketball + basketball, "Basketball").single()
        assertEquals("A vs B", nba.title)
        listOf(game, Guide.cricGo(go).single(), Football.listings(football).single(), nba)
            .forEach { assertEquals(1797840000000L, it.startMillis) }
        assertNull(Guide.cricGo(go.replace("08:00", "28:00")).single().startMillis)
    }

    @Test fun localDayAndSeasonalOffsets() {
        val melbourne = FixtureTimes(TimeZone.getTimeZone("Australia/Melbourne"), Locale.US)
        val honolulu = FixtureTimes(TimeZone.getTimeZone("Pacific/Honolulu"), Locale.US)
        val start = 1797840000000L
        assertEquals("19:00", melbourne.time(start))
        assertEquals("Mon 21 Dec", melbourne.date(start))
        assertEquals("22:00", honolulu.time(start))
        assertEquals("Sun 20 Dec", honolulu.date(start))
        assertEquals("18:00", melbourne.time(start - 150L * 86400000))
        assertEquals("—", melbourne.time(null))
        assertNull(melbourne.date(null))
    }

    @Test fun footyRelativePlayer() {
        val event = "https://www.footystreams.pk/events/world-darts-championship"
        val wrapper = "https://playeraio.top/bravo/world-darts-championship/142"
        val embed = "https://streamer.st/embed/sky-sports-darts-33944_540p"
        val pages = mutableMapOf(
            event to """<a href="$wrapper">Watch</a>""",
            wrapper to """<iframe src="/player.php?url=$embed#player=clappr#autoplay=true"></iframe>""",
            embed to "<script>player()</script>"
        )
        fun discover() = FootyStreams.discover(event) { url, _ -> pages.getValue(url) }
        assertThrows(FootyStreams.WebPlayerOnly::class.java) { discover() }
        pages[embed] = """<source src="https://streamer.st/darts.m3u8">"""
        assertEquals("https://streamer.st/darts.m3u8", discover().single().url)
        pages[wrapper] = """<iframe src="/player.php?url=https://unrelated.invalid/embed/darts"></iframe>"""
        assertTrue(discover().isEmpty())
    }

    @Test fun nativeLinksOnly() {
        val sample = """<a href="https://playeraio.top/player.php?url=https%3A%2F%2Fstreamer.st%2Ftest.m3u8">Watch</a>
            <a href="https://streamer.st/test.m3u8">Repeat</a>
            <a href="https://streamer.st/embed/test">Browser</a>
            <a href="https://unrelated.invalid/ad.m3u8">Ad</a>"""
        assertEquals(listOf("https://streamer.st/test.m3u8"), FootyStreams.nativeLinks(sample))
        assertTrue(FootyStreams.nativeLinks("Coming soon").isEmpty())
        assertEquals(channels.size, channels.distinctBy { it.url }.size)
        assertTrue(channels.all { validSource(it.url) })
    }

    @Test fun websitesAndPlaybackRoutes() {
        assertEquals(channels.size, Website.entries.sumOf { it.channels.size })
        channels.forEach { channel ->
            val site = requireNotNull(Website.forUrl(channel.url))
            assertTrue(channel in site.channels)
            assertTrue(site.sports.isNotEmpty())
        }
        assertEquals(Website.CRICGO, Website.forUrl("https://cricgo.pro/events/game"))
        assertEquals(Website.SBS, Website.forUrl("https://crichd.sbs/live/game/#key"))
        assertEquals(Website.FOOTY, Website.forUrl("https://www.footystreams.pk/events/game"))
        val direct = "https://media.example/test.mpd"
        assertEquals(Stream(direct), Sources.resolve(direct))
        assertTrue(channels.single { it.name == "Willow" }.videoOnly)
        assertFalse(channels.single { it.name == "Willow Cricket" }.videoOnly)
    }

    @Test fun liveFirstKeepsUnknownAndOfflineSelectable() {
        val (unavailable, unknown, live) = channels.take(3)
        Availability.record(unavailable.url, false)
        Availability.record(live.url, true)
        assertEquals(listOf(live, unknown, unavailable),
            Availability.sorted(listOf(unavailable, unknown, live)))
    }
}
