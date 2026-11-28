package com.tenri.daftarbelanja.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeyValidatorTest {
    @Test
    fun acceptsAndTrimsPlausibleOpenAiKey() {
        val key = "test-openai-api-key-1234567890"

        assertEquals(key, normalizeOpenAiApiKey("  $key  "))
    }

    @Test
    fun rejectsBlankKey() {
        assertNull(normalizeOpenAiApiKey("   "))
    }

    @Test
    fun rejectsTooShortKey() {
        assertNull(normalizeOpenAiApiKey("sk-short"))
    }
}
