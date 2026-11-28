package com.tenri.daftarbelanja.security

private const val MINIMUM_API_KEY_LENGTH = 20

fun normalizeOpenAiApiKey(rawValue: String): String? =
    rawValue.trim().takeIf { it.length >= MINIMUM_API_KEY_LENGTH }
