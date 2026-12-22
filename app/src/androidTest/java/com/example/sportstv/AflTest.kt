package com.example.sportstv

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AflTest {
    private val sample = """{"content":[{"name":"Home v Away","contentReference":{"type":"AFL_MATCH"},
        "channels":[{"info":{"channelTypes":[{"mediaType":"VIDEO"}]},
        "startDateTime":"2026-08-22T00:50:00Z","endDateTime":"2026-08-22T03:46:00Z",
        "customAttributes":[{"name":"brightcove_videoid_web","value":"12345678"}]}]}]}"""

    @Test fun matchWindows() {
        val fixture = Afl.fixtures(JSONObject(sample), 0).single()
        val start = requireNotNull(fixture.startMillis)
        val end = requireNotNull(fixture.endMillis)
        assertEquals(Provider.AFL, Provider.forUrl(fixture.url))
        assertTrue(Afl.feeds(fixture.url, start - 1).isEmpty())
        assertEquals(fixture.url, Afl.feeds(fixture.url, start).single().url)
        assertTrue(Afl.feeds(fixture.url, end).isEmpty())
        assertTrue(Afl.fixtures(JSONObject(sample), end).isEmpty())
    }

    @Test fun excludeNonMatchesAndNonWebBroadcasts() {
        for (key in listOf("VIDEO", "AFL_MATCH", "brightcove_videoid_web", "12345678"))
            assertTrue(Afl.fixtures(JSONObject(sample.replace(key, "other")), 0).isEmpty())
    }

    @Test fun liveHlsOnly() {
        val url = "https://afl-live-example.akamaized.net/stream.m3u8"
        val data = JSONObject("""{"duration":0,"sources":[{"src":"$url"}]}""")
        assertEquals(url, Afl.liveSource(data).url)
        assertThrows(IllegalArgumentException::class.java) { Afl.liveSource(data.put("duration", 90)) }
        data.put("duration", 0).getJSONArray("sources").getJSONObject(0).put("key_systems", JSONObject())
        assertThrows(IllegalStateException::class.java) { Afl.liveSource(data) }
    }
}
