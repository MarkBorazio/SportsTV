package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class FootyGuideTest {
    @Test fun recognizesBothEventHostsAndRejectsLookalikes() {
        for (host in listOf("footystreams.st", "www.footystreams.pk")) {
            val url = "https://$host/events/atlanta-hawks-vs-detroit-pistons"
            val fixture = Guide.footy("""<a href="$url/"></a>""", "Basketball").single()
            assertEquals(url, fixture.url)
            assertTrue(Guide.footyEvent.matches(fixture.url))
        }
        assertTrue(Guide.footy("""<a href="https://footystreams.st.example/events/game"></a>""", "Basketball").isEmpty())
    }
}
