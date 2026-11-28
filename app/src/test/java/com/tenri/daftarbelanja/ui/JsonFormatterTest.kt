package com.tenri.daftarbelanja.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonFormatterTest {
    @Test
    fun prettyPrintsValidJson() {
        val formatted = formatJsonForDisplay("""{"model":"deepseek","stream":false}""")

        assertTrue(formatted.lines().size > 1)
        assertTrue(formatted.contains("\n"))
        assertTrue(formatted.contains("    \"model\""))
    }


    @Test
    fun elidesBase64ImageDataUrls() {
        val formatted = formatJsonForDisplay("""{"image":"data:image/jpeg;base64,abcdef"}""")

        assertTrue(formatted.contains("<image data omitted, 6 chars>"))
        assertFalse(formatted.contains("abcdef"))
    }

    @Test
    fun keepsOriginalTextWhenJsonIsInvalid() {
        val raw = "bukan json"

        assertEquals(raw, formatJsonForDisplay(raw))
    }
}
