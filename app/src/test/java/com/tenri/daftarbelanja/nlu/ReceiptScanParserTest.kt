package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ReceiptScanParserTest {
    @Test
    fun parsesValidReceiptPayload() {
        val result = parseReceiptScanPayload(
            """
            {
              "store":"Alfamart",
              "date":"10-01-2026",
              "items":[
                {"name":"CHITATO SP P65G","quantity":1,"unit":null,"unit_price":12900,"total_price":12900},
                {"name":"ULTRA M FCT125ML","quantity":2,"unit":null,"unit_price":4500,"total_price":9000}
              ],
              "total_item":2,
              "total_discount":800,
              "total_shopping":21900,
              "cash":25000,
              "change":3100
            }
            """.trimIndent(),
        )

        assertEquals("Alfamart", result.store)
        assertEquals("10-01-2026", result.date)
        assertEquals(2, result.items.size)
        assertEquals("CHITATO SP P65G", result.items[0].name)
        assertEquals(1.0, result.items[0].quantity!!, 0.0001)
        assertEquals(12900L, result.items[0].unitPrice)
        assertEquals(9000L, result.items[1].totalPrice)
        assertEquals(800L, result.totalDiscount)
        assertEquals(21900L, result.totalShopping)
    }

    @Test
    fun parsesMarkdownFenceAndIndonesianNumberStrings() {
        val result = parseReceiptScanPayload(
            """
            ```json
            {
              "store":"Alfamart",
              "date":"10-01-2026",
              "items":[
                {"name":"ICHITAN NT300ML","quantity":"1","unit":null,"unit_price":"9.200","total_price":"9.200"}
              ],
              "total_item":"1",
              "total_discount":"800",
              "total_shopping":"9.200",
              "cash":"10.000",
              "change":"800"
            }
            ```
            """.trimIndent(),
        )

        assertEquals(9200L, result.items[0].unitPrice)
        assertEquals(9200L, result.totalShopping)
        assertEquals(10000L, result.cash)
        assertEquals(1, result.totalItems)
    }

    @Test
    fun rejectsEmptyItems() {
        assertThrows(IllegalArgumentException::class.java) {
            parseReceiptScanPayload("""{"items":[],"total_item":0}""")
        }
    }

    @Test
    fun rejectsMissingItems() {
        assertThrows(IllegalArgumentException::class.java) {
            parseReceiptScanPayload("""{"store":"Alfamart"}""")
        }
    }
}
