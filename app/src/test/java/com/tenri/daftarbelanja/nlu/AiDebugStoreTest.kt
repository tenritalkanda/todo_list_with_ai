package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiDebugStoreTest {
    @Test
    fun keepsOnlyLatestExchange() {
        val store = AiDebugStore()

        store.recordRequest("""{"first":true}""")
        store.recordResponse("""{"ok":true}""")
        store.recordRequest("""{"second":true}""")

        val exchange = store.lastExchange.value!!
        assertEquals("""{"second":true}""", exchange.requestJson)
        assertNull(exchange.responseJson)
        assertNull(exchange.errorMessage)
    }

    @Test
    fun recordErrorPreservesReceivedResponse() {
        val store = AiDebugStore()

        store.recordRequest("""{"request":true}""")
        store.recordResponse("""{"bad":true}""")
        store.recordError("parse failed")

        val exchange = store.lastExchange.value!!
        assertEquals("""{"bad":true}""", exchange.responseJson)
        assertEquals("parse failed", exchange.errorMessage)
    }
}
