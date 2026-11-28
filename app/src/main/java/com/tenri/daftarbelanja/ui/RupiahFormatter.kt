package com.tenri.daftarbelanja.ui

import kotlin.math.abs

fun formatRupiah(value: Long?): String {
    if (value == null) return "-"
    val sign = if (value < 0) "-" else ""
    val digits = abs(value).toString()
    val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
    return "${sign}Rp$grouped"
}
