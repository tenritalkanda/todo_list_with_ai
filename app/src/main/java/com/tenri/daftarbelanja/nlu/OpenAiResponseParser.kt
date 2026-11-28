package com.tenri.daftarbelanja.nlu

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class OpenAiTextResponse(
    val outputText: String?,
    val totalTokens: Int?,
)

@Serializable
private data class ResponsesEnvelope(
    val output: List<ResponseOutputItem> = emptyList(),
    val usage: ResponseUsage? = null,
)

@Serializable
private data class ResponseOutputItem(
    val type: String? = null,
    val content: List<ResponseContentItem> = emptyList(),
)

@Serializable
private data class ResponseContentItem(
    val type: String? = null,
    val text: String? = null,
)

@Serializable
private data class ResponseUsage(
    val total_tokens: Int? = null,
)

private val openAiJson = Json { ignoreUnknownKeys = true }

fun parseOpenAiResponse(payload: String): OpenAiTextResponse {
    val envelope = openAiJson.decodeFromString<ResponsesEnvelope>(payload)
    val text = envelope.output
        .filter { it.type == "message" }
        .flatMap { it.content }
        .firstOrNull { it.type == "output_text" && !it.text.isNullOrBlank() }
        ?.text
    return OpenAiTextResponse(text, envelope.usage?.total_tokens)
}
