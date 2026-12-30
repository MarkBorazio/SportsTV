package com.example.sportstv

import org.junit.Assert.*
import org.junit.Test

class AccentThemeTest {
    @Test fun choosesReadableForegroundAcrossRgbRange() {
        for (r in 0..255 step 17) for (g in 0..255 step 17) for (b in 0..255 step 17) {
            val background = (0xff shl 24) or (r shl 16) or (g shl 8) or b
            val foreground = AccentTheme.foreground(background)
            assertTrue("Low contrast for $background", AccentTheme.contrast(background, foreground) >= 4.5)
        }
        assertEquals(0xffffffff.toInt(), AccentTheme.foreground(0xff000000.toInt()))
        assertEquals(0xff000000.toInt(), AccentTheme.foreground(0xffffffff.toInt()))
    }

    @Test fun parsesOnlyCompleteRgbValues() {
        assertEquals(0xff123abc.toInt(), AccentTheme.parseHex("#123aBC"))
        assertEquals(0xff123abc.toInt(), AccentTheme.parseHex("123ABC"))
        assertNull(AccentTheme.parseHex("#123"))
        assertNull(AccentTheme.parseHex("#12345z"))
        assertEquals("#123ABC", AccentTheme.hex(0xff123abc.toInt()))
    }
}
