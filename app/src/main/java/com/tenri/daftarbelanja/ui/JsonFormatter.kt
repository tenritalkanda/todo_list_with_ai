package com.tenri.daftarbelanja.ui

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private val prettyJson = Json { prettyPrint = true }

fun formatJsonForDisplay(rawValue: String): String = runCatching {
    val element = Json.parseToJsonElement(rawValue)
    prettyJson.encodeToString(JsonElement.serializer(), element)
}.getOrElse { rawValue }
