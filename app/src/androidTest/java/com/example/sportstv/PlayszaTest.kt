package com.example.sportstv

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayszaTest {
    @Test fun bundledChannelSkipsWatchAndRepairsStaleMapping() {
        val url = "https://playsza.st/player.php?id=fox501"
        val calls = mutableListOf<String>()
        val routes = PlayszaRoutes(read = { address, _ ->
            calls += address
            when {
                address == url -> "fid='new'"
                address.endsWith("v=new") -> """return (["https://example.org/new.m3u8"].join(""))"""
                else -> "missing"
            }
        })
        val steps = mutableListOf<Resolution.Step>()
        Resolution.trace(steps) { routes.playlist(url, false, Catalog.embed(url)) }
        assertEquals(listOf("https://playsza.st/uembed.php?v=fox501a", url,
            "https://playsza.st/uembed.php?v=new"), calls)
        assertEquals(Resolution.Step.HTML_FALLBACK, steps[2])
        routes.playlist(url, false, Catalog.embed(url))
        assertEquals(4, calls.size)
    }

    @Test fun distinguishColdRetryFromDirectFallback() {
        val retry = listOf(Resolution.Step.HTML_RETRY, Resolution.Step.EMBED_HTML)
        val cold = mutableListOf(Resolution.Step.INITIAL_HTML, Resolution.Step.EMBED_HTML)
        Resolution.appendAttempt(cold, retry)
        assertEquals(Resolution.Step.HTML_RETRY, cold[2])
        for (route in listOf(Resolution.Step.DIRECT, Resolution.Step.CACHE)) {
            val history = mutableListOf(route)
            Resolution.appendAttempt(history, retry)
            assertEquals(Resolution.Step.HTML_FALLBACK, history[1])
        }
    }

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
        fun traced(reuse: Boolean, vararg expected: String): String {
            val steps = mutableListOf<Resolution.Step>()
            val result = Resolution.trace(steps) { routes.playlist(watch, reuse) }
            assertEquals(expected.toList(), steps.map { it.name })
            return result
        }
        val first = traced(false, "INITIAL_HTML", "EMBED_HTML")
        assertEquals(2, calls.size)
        assertEquals(first, traced(true, "CACHE"))
        assertEquals(2, calls.size)
        clock = 45_000L
        traced(true, "DIRECT", "EMBED_HTML")
        assertEquals(3, calls.size)
        id = "two"
        assertEquals("https://example.org/two.m3u8?expires=100", traced(false, "DIRECT", "EMBED_HTML", "HTML_FALLBACK", "EMBED_HTML"))
        assertEquals(watch, calls[4])
        routes.invalidate(null)
        routes.playlist(watch, true)
        assertEquals(watch, calls[6])
    }
}
