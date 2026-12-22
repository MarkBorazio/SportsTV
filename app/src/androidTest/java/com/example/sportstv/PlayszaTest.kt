package com.example.sportstv

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayszaTest {
    @Test fun directPlaylistThenEmbedThenWatchFallback() {
        val watch = "https://playsza.st/player.php?id=test"
        var clock = 0L
        var id = "one"
        val calls = mutableListOf<String>()
        val routes = PlayszaRoutes({ url, _ ->
            calls += url
            when {
                url == watch -> "fid='$id'"
                url.endsWith("v=$id") -> """return (["https://example.org/$id.m3u8?expires=100"].join(""))"""
                else -> "missing"
            }
        }, { clock }, { clock })
        val first = routes.playlist(watch, false)
        assertEquals(2, calls.size)
        assertEquals(first, routes.playlist(watch, true))
        assertEquals(2, calls.size)
        clock = 45_000L
        routes.playlist(watch, true)
        assertEquals(3, calls.size)
        id = "two"
        assertEquals("https://example.org/two.m3u8?expires=100", routes.playlist(watch, false))
        assertEquals(watch, calls[4])
        routes.invalidate(null)
        routes.playlist(watch, true)
        assertEquals(watch, calls[6])
    }
}
