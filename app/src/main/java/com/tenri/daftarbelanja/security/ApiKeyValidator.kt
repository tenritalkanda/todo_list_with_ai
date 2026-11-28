package com.tenri.daftarbelanja.security

private const val MINIMUM_API_KEY_LENGTH = 20
private const val CODING_PORTAL_KEY_PREFIX = "ppe-sk-"

fun normalizeCodingPortalApiKey(rawValue: String): String? =
    rawValue.trim().takeIf { it.startsWith(CODING_PORTAL_KEY_PREFIX) && it.length >= MINIMUM_API_KEY_LENGTH }
