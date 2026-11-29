package com.tenri.daftarbelanja.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingItemFormatterTest {
    @Test
    fun formatsWholeQuantityWithoutDecimal() {
        assertEquals("2 kg", formatItemQuantity(2.0, "kg"))
    }

    @Test
    fun formatsFractionalQuantityWithIndonesianDecimalSeparator() {
        assertEquals("2,5 liter", formatItemQuantity(2.5, "liter"))
    }

    @Test
    fun formatsQuantityWithoutUnit() {
        assertEquals("3", formatItemQuantity(3.0, null))
    }

    @Test
    fun formatsEmptyQuantityForInput() {
        assertEquals("", formatQuantityInput(null))
        assertEquals("2,5", formatQuantityInput(2.5))
    }

    @Test
    fun parsesQuantityInputWithCommaOrDot() {
        assertEquals(2.5, parseQuantityInput("2,5"))
        assertEquals(3.0, parseQuantityInput(" 3 "))
        assertEquals(null, parseQuantityInput(""))
        assertEquals(null, parseQuantityInput("dua"))
    }
}
