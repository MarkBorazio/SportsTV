package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class LiveTvRouteTest {
    @Test fun acceptsOnlyPublishedGuideAndBroadcastRoutes() {
        val page = "https://livetv.sx/enx/eventinfo/779287636_adelaide_united/"
        val feed = "https://livetv.sx/webplayer2.php?t=tvope&c=269484&lang=en&eid=779287636&lid=3093257&ci=150&si=1"
        assertTrue(LiveTv.owns(page))
        assertTrue(LiveTv.owns(feed))
        assertFalse(LiveTv.owns(feed.replace("tvope", "acestream")))
        assertFalse(LiveTv.owns(page.replace("livetv.sx", "livetv.sx.evil.example")))
        assertFalse(LiveTv.owns("https://crichd.sbs/live/game/"))
    }
}
