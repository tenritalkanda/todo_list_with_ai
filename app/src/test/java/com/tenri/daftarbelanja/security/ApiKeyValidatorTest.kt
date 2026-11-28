package com.tenri.daftarbelanja.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiKeyValidatorTest {
    @Test
    fun acceptsAndTrimsCodingPortalKey() {
        val key = "ppe-sk-test-key-1234567890"

        assertEquals(key, normalizeCodingPortalApiKey("  $key  "))
    }

    @Test
    fun rejectsBlankKey() {
        assertNull(normalizeCodingPortalApiKey("   "))
    }

    @Test
    fun rejectsTooShortKey() {
        assertNull(normalizeCodingPortalApiKey("ppe-sk-short"))
    }

    @Test
    fun rejectsNonCodingPortalKey() {
        assertNull(normalizeCodingPortalApiKey("sk-openai-test-key-1234567890"))
    }
}
