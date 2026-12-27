package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class SharedGuideRoutesTest {
    @Test fun validatesPublishedRoutes() {
        assertTrue(SharedGuides.JUSTIN.owns("https://justintv.me/a-league/stream/2/city-united"))
        assertTrue(SharedGuides.MAIN.owns("https://mainsports.im/city-united/2/soccer"))
        assertTrue(VipLeague.owns("https://vipleague.gd/stream/epl/2/city-united"))
        assertFalse(VipLeague.owns("https://vipleague.gd.evil.example/stream/epl/city-united"))
        assertTrue(LeagueSt.owns("https://vertex.st/ch?id=6"))
        assertFalse(LeagueSt.owns("https://vertex.st/ch?id=6&other=1"))
    }
}
