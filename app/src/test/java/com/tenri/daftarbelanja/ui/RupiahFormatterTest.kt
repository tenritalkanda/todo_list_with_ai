package com.tenri.daftarbelanja.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RupiahFormatterTest {
    @Test
    fun formatsRupiahWithIndonesianThousandSeparators() {
        assertEquals("Rp51.900", formatRupiah(51900))
        assertEquals("Rp500", formatRupiah(500))
        assertEquals("Rp1.250.000", formatRupiah(1250000))
    }

    @Test
    fun formatsNullAsUnknown() {
        assertEquals("-", formatRupiah(null))
    }
}
