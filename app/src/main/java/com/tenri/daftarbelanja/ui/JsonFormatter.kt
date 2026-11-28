package com.tenri.daftarbelanja.ui

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private val prettyJson = Json { prettyPrint = true }

fun formatJsonForDisplay(rawValue: String): String {
    val displayValue = imageDataUrlRegex.replace(rawValue) { match ->
        val prefix = match.value.substringBeforeLast(',')
        val dataLength = match.value.substringAfterLast(',').length
        "$prefix,<image data omitted, $dataLength chars>"
    }
    return runCatching {
        val element = Json.parseToJsonElement(displayValue)
        prettyJson.encodeToString(JsonElement.serializer(), element)
    }.getOrElse { displayValue }
}

private val imageDataUrlRegex = Regex("data:image/[^;]+;base64,[A-Za-z0-9+/=]+")
