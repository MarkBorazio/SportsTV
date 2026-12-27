package com.example.sportstv

import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class GuideTest {
    @Test fun changedProviderMarkupIsDifferentFromAnEmptySchedule() {
        val empty = emptyList<Fixture>()
        assertTrue(empty.checkedListing("No upcoming matches", "match-card").isEmpty())
        assertTrue(empty.checkedListing("<section class='match-card'></section>", "match-card").isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            empty.checkedListing("<html>Unexpected page</html>", "match-card")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LiveLeagues.fixtures("Golf", "data-schedule-layout <article class='event-match-card'>changed</article>")
        }
    }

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

    @Test fun feedMarkupAllowsNestedLabelsAndReorderedAttributes() {
        val row = """<TR><TD class='name'><b>Fox Cricket</b></TD><TD>English</TD>
            <TD><span><A target='_blank' HREF='https://playsza.st/player.php?id=fox'>Watch</A></span></TD></TR>"""
        assertEquals("Fox Cricket · English", Guide.streams(row).single().name)
        assertTrue(Guide.streams(row.replace("playsza.st", "example.org")).isEmpty())
        val football = """<div DATA-EMBED='https://ondemand.st/player/hls/?name=Fox&amp;url=https%3A%2F%2Fmessi.damitv.st%2Fc%2F0123456789.m3u8'></div>"""
        val feed = Football.feeds("https://crichd.sbs/live/game/", football).single().first
        assertEquals("Fox", feed.name)
        assertTrue(feed.url.endsWith("#0123456789.m3u8"))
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
            <div data-start="2026-12-21T08:00:00.000Z" data-end="2026-12-21T09:00:00Z"></div>
            <div><img src="a">A</div><div><img src="b">B</div></a>"""
        val game = Guide.cricket(cricket).single()
        assertEquals("A & B", game.title)
        val nba = Guide.footy(basketball + basketball, "Basketball").single()
        assertEquals("A vs B", nba.title)
        assertEquals(1797843600000L, nba.endMillis)
        listOf(game, Guide.cricGo(go).single(), Football.listings(football).single(), nba)
            .forEach { assertEquals(1797840000000L, it.startMillis) }
        assertNull(Guide.cricGo(go.replace("08:00", "28:00")).single().startMillis)
    }

    @Test fun localDayAndSeasonalOffsets() {
        val melbourne = FixtureTimes(TimeZone.getTimeZone("Australia/Melbourne"), Locale.US)
        val honolulu = FixtureTimes(TimeZone.getTimeZone("Pacific/Honolulu"), Locale.US)
        val start = 1797840000000L
        assertEquals("7:00 PM", melbourne.time(start))
        assertEquals("Mon 21 Dec", melbourne.date(start))
        assertEquals("10:00 PM", honolulu.time(start))
        assertEquals("Sun 20 Dec", honolulu.date(start))
        assertEquals("6:00 PM", melbourne.time(start - 150L * 86400000))
        assertEquals("—", melbourne.time(null))
        assertNull(melbourne.date(null))
    }

    @Test fun scheduleUsesStartAndEndBoundaries() {
        val game = Fixture("Game", "url", "league", 100L, "Sport", 200L)
        val pending = game.copy(startMillis = null, endMillis = null)
        assertEquals(listOf(game), Schedule(listOf(game), 99).upcoming)
        assertEquals(listOf(game), Schedule(listOf(game), 100).live)
        assertEquals(200L, Schedule(listOf(game), 150).nextChange)
        val after = Schedule(listOf(game, pending), 200)
        assertTrue(after.live.isEmpty())
        assertEquals(listOf(pending), after.upcoming)
        val clock = FixtureTimes(TimeZone.getTimeZone("UTC"), Locale.US)
        assertEquals("12:00 AM", clock.time(0))
        assertEquals("12:00 PM", clock.time(43200000))
    }

    @Test fun footyProviders() {
        val event = "https://www.footystreams.pk/events/example"
        val first = "https://playeraio.top/bravo/example/1"
        val second = "https://playeraio.top/bravo/example/2"
        val viv = "https://vivtops.st/frame/espn-123?source=0"
        val clap = "https://clapperlatest.universaltokenforall.st/frame/espn-123?source=0"
        val ec = "https://streamec.st/embed/ch3.php"
        val center = "https://embedcenter.st/embed/ch3.php"
        val player = "https://embedcenter.st/embed/hls_co.php?stream=example"
        val hls = "https://hlslatest.universaltokenforall.st/live/example/index.m3u8"
        val pages = mutableMapOf(
            event to """<a href="$first">Watch</a><a href="$second">Watch</a>""",
            first to """<iframe src="/player.php?url=$viv#player=clappr"></iframe>""",
            second to """<iframe src="/player.php?url=$ec"></iframe>""",
            viv to """<iframe src="$clap"></iframe>""",
            clap to """<script id="player-options" type="application/json">{"source":"$hls"}</script>""",
            ec to """<iframe src="//embedcenter.st/embed/ch3.php"></iframe>""",
            center to """<iframe src="//embedcenter.st/embed/hls_co.php?stream=example"></iframe>""",
            player to """const cdnUrl = "https://edgestream3.pro/sh/access/example";"""
        )
        fun read(url: String, parent: String?) = pages.getValue(url)
        assertEquals(listOf(viv, ec), FootyStreams.discover(event, ::read).map { it.url })
        assertEquals(hls, FootyPlayer.resolve(viv, ::read).url)
        assertTrue(FootyPlayer.resolve(ec, ::read).segmentList)
        pages[viv] = """<iframe src="https://unrelated.invalid/frame/example"></iframe>"""
        assertThrows(java.io.IOException::class.java) { FootyPlayer.resolve(viv, ::read) }
        pages[event] = """<div class="data-countdown"></div>"""
        assertThrows(FootyStreams.NoLinksPublished::class.java) { FootyStreams.discover(event, ::read) }
        pages[event] = """<a href="$first">Watch</a>"""
        pages[first] = """<iframe src="/player.php?url=https://streamer.st/embed/nba/date/game/away_540p"></iframe>"""
        pages["https://streamer.st/embed/nba/date/game/away_540p"] = "<script></script>"
        assertThrows(FootyStreams.WebPlayerOnly::class.java) { FootyStreams.discover(event, ::read) }
    }

    @Test fun segmentListConversion() {
        val sample = """{"target_duration":5,"segments":[
            {"sn":11,"cc":1,"duration":4.0,"url":"https://example.tiktokcdn-us.com/one"},
            {"sn":12,"cc":2,"duration":4.1,"url":"https://example.tiktokcdn-us.com/two"}]}"""
        val playlist = FootyPlayer.playlist(sample)
        assertTrue(playlist.contains("#EXT-X-MEDIA-SEQUENCE:11"))
        assertTrue(playlist.contains("#EXT-X-DISCONTINUITY"))
        assertTrue(playlist.contains("#EXTINF:4.1,"))
        assertThrows(IllegalArgumentException::class.java) { FootyPlayer.playlist(sample.replace("12,", "14,")) }
        assertThrows(IllegalArgumentException::class.java) { FootyPlayer.playlist(sample.replace("tiktokcdn-us.com", "invalid")) }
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
        assertEquals(Provider.SPORT1.channels.single().url,
            FootyStreams.feeds(event, { _, _ -> error("Unexpected page request") }, false).single().url)
        fun options() = FootyStreams.feeds(event, { url, _ -> pages.getValue(url) }, true)
        assertEquals(Provider.SPORT1.channels.single().url, options().single().url)
        pages[embed] = """<source src="https://streamer.st/darts.m3u8">"""
        assertEquals("https://streamer.st/darts.m3u8", discover().single().url)
        assertEquals(2, options().size)
        assertEquals("https://streamer.st/darts.m3u8", options().first().url)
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

    @Test fun providersAndPlaybackRoutes() {
        assertEquals(channels.size, Provider.entries.sumOf { it.channels.size })
        channels.forEach { channel ->
            val site = requireNotNull(Provider.forUrl(channel.url))
            assertTrue(channel in site.channels)
            assertTrue(site.sports.isNotEmpty() || site.directCatalog && Sources.resolve(channel.url).url == channel.url)
        }
        assertEquals(Provider.CRICGO, Provider.forUrl("https://cricgo.pro/events/game"))
        assertEquals(Provider.SBS, Provider.forUrl("https://crichd.sbs/live/game/#key"))
        assertEquals(Provider.FOOTY, Provider.forUrl("https://www.footystreams.pk/events/game"))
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
