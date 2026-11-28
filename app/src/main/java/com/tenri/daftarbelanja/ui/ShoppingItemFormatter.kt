package com.tenri.daftarbelanja.ui

import java.math.BigDecimal

fun formatItemQuantity(quantity: Double?, unit: String?): String? {
    val formattedQuantity = quantity?.let {
        BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')
    }
    return listOfNotNull(formattedQuantity, unit).joinToString(" ").ifEmpty { null }
}
