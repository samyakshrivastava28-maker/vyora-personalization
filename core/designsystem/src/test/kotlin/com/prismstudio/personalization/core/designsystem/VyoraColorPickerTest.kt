package com.prismstudio.personalization.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VyoraColorPickerTest {

    @Test
    fun `hex formatting and parsing preserve 8-digit AARRGGBB alpha and 6-digit RRGGBB`() {
        val semiCyan = 0x8067E8F9L
        assertEquals("#8067E8F9", formatColorHex(semiCyan, includeAlpha = true))
        assertEquals("#67E8F9", formatColorHex(semiCyan, includeAlpha = false))
        assertEquals(semiCyan, parseColorHex("#8067E8F9", allowAlpha = true))
        assertEquals(0xFF67E8F9L, parseColorHex("67E8F9", allowAlpha = true))
        assertNull(parseColorHex("ZZZZZZ", allowAlpha = true))
    }
}
