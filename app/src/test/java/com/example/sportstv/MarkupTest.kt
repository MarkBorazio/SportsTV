package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class MarkupTest {
    @Test fun readsAttributesAcrossHtmlStyles() {
        val tag = Markup.elements("""<A CLASS='extra stream-link-item' data-note="a > b" HREF=/afl/game-1-live-streaming>""").single()
        assertEquals("a", tag.name)
        assertTrue(tag.hasClass("stream-link-item"))
        assertEquals("a > b", tag.attrs["data-note"])
        assertEquals("/afl/game-1-live-streaming", tag.attrs["href"])
        assertEquals("a&b", Markup.elements("""<i data-url='a&amp;b'>""").single().attrs["data-url"])
    }

    @Test fun broadcastLinksAllowAttributeChanges() {
        val page = """<A CLASS='extra stream-link-item' HREF='/afl/game-1-live-streaming'></A>
            <a href=/afl/game-2-live-streaming class="stream-link-item extra"></a>
            <a href='/afl/other-live-streaming' class='advertisement'></a>"""
        assertEquals(2, LiveLeagues.options(LiveLeagues.home, page).size)
    }
}
