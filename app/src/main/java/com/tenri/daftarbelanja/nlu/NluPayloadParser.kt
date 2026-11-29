package com.tenri.daftarbelanja.nlu

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

sealed interface ParsedNlu {
    data class Actions(val actions: List<ShoppingAction>) : ParsedNlu
    data class Clarification(val message: String) : ParsedNlu
    data object Unknown : ParsedNlu
}

@Serializable
private data class NluPayloadDto(
    val type: String,
    val actions: List<NluActionDto> = emptyList(),
    val clarification: String? = null,
)

@Serializable
private data class NluActionDto(
    val type: String,
    val items: List<NluItemDto> = emptyList(),
    val targetName: String? = null,
    val newName: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val isBought: Boolean? = null,
    val allMatches: Boolean? = null,
)

@Serializable
private data class NluItemDto(
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
)

private val nluJson = Json { ignoreUnknownKeys = true }

fun parseNluPayload(payload: String): ParsedNlu {
    val normalizedPayload = unwrapMarkdownJson(payload)
    val dto = nluJson.decodeFromString<NluPayloadDto>(normalizedPayload)
    if (dto.type == "clarification") {
        return ParsedNlu.Clarification(
            dto.clarification?.takeIf { it.isNotBlank() }
                ?: "Perintahnya belum jelas. Bisa diulang dengan cara lain?",
        )
    }
    if (dto.type != "actions") {
        // Model kadang menjawab unknown sambil tetap menulis pesan penolakan
        // (mis. input jelas bukan barang belanja) — pesan itu tetap disampaikan.
        val refusalMessage = dto.clarification?.takeIf { it.isNotBlank() }
        return if (refusalMessage != null) ParsedNlu.Clarification(refusalMessage) else ParsedNlu.Unknown
    }

    val actions = dto.actions.mapNotNull { action ->
        when (action.type) {
            "add" -> ShoppingAction.Add(
                action.items.map { ItemSpec(it.name, it.quantity, it.unit) },
            )
            "update" -> ShoppingAction.Update(
                targetName = action.targetName,
                newName = action.newName,
                quantity = action.quantity,
                unit = action.unit,
                isBought = action.isBought,
            )
            "delete" -> ShoppingAction.Delete(action.targetName, action.allMatches == true)
            "search" -> ShoppingAction.Search(action.targetName)
            "read" -> ShoppingAction.Read
            else -> null
        }
    }
    return if (actions.isEmpty()) ParsedNlu.Unknown else ParsedNlu.Actions(actions)
}

// Model kadang tetap membungkus output dengan fence ```json walaupun
// prompt sudah melarang — kupas dulu sebelum di-parse.
fun unwrapMarkdownJson(payload: String): String {
    val lines = payload.trim().lines()
    return if (lines.size >= 3 && lines.first().trim().startsWith("```") && lines.last().trim() == "```") {
        lines.subList(1, lines.lastIndex).joinToString("\n").trim()
    } else {
        payload.trim()
    }
}
