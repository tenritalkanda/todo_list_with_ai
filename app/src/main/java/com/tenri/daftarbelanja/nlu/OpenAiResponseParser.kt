package com.tenri.daftarbelanja.nlu

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class OpenAiTextResponse(
    val outputText: String?,
    val totalTokens: Int?,
)

@Serializable
private data class ChatCompletionEnvelope(
    val choices: List<ChatCompletionChoice> = emptyList(),
    val usage: ChatCompletionUsage? = null,
)

@Serializable
private data class ChatCompletionChoice(
    val message: ChatCompletionMessage? = null,
)

@Serializable
private data class ChatCompletionMessage(
    val content: String? = null,
)

@Serializable
private data class ChatCompletionUsage(
    val total_tokens: Int? = null,
)

private val openAiJson = Json { ignoreUnknownKeys = true }

fun parseChatCompletionResponse(payload: String): OpenAiTextResponse {
    val envelope = openAiJson.decodeFromString<ChatCompletionEnvelope>(payload)
    val text = envelope.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
    return OpenAiTextResponse(text, envelope.usage?.total_tokens)
}
