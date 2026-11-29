package com.tenri.daftarbelanja.ui

import java.math.BigDecimal

fun formatItemQuantity(quantity: Double?, unit: String?): String? {
    val formattedQuantity = formatQuantityInput(quantity)
    return listOfNotNull(formattedQuantity.ifEmpty { null }, unit).joinToString(" ").ifEmpty { null }
}

fun formatQuantityInput(quantity: Double?): String =
    quantity?.let {
        BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')
    }.orEmpty()

fun parseQuantityInput(text: String): Double? =
    text.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
