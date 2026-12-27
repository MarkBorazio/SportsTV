package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class CricHdIsRoutesTest {
    @Test fun validatesMatchRoutes() {
        val page = "https://crichd.is/series-2026/team-a-vs-team-b"
        assertTrue(CricHdIs.owns(page))
        assertFalse(CricHdIs.owns(page.replace("crichd.is", "crichd.is.example")))
        assertFalse(CricHdIs.owns("$page?redirect=1"))
        assertFalse(CricHdIs.owns("https://crichd.is/schedule"))
    }

    @Test fun extractsOnlyMatchingPublicPlayerConfiguration() {
        val frame = "https://freecdn.st/hembedplayer/csstream6/1/960/540"
        val encoded = "a".repeat(54) + "X" + "b".repeat(30)
        val config = """ea = "005.cdnplayer.eu"; var hlsUrl = "https://" + ea + "/live/csstream6/playlist.m3u8?id=1006&pk="; var pk = "$encoded";"""
        assertEquals("https://005.cdnplayer.eu/live/csstream6/playlist.m3u8?id=1006&pk=" +
            "a".repeat(54) + "b".repeat(30), CricHdIs.playlist(frame, config))
        assertThrows(IllegalArgumentException::class.java) {
            CricHdIs.playlist(frame.replace("csstream6", "csstream1"), config)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CricHdIs.playlist(frame.replace("freecdn.st", "freecdn.st.example"), config)
        }
        assertThrows(IllegalStateException::class.java) {
            CricHdIs.playlist(frame, config.replace("005.cdnplayer.eu", "example.org"))
        }
    }
}
