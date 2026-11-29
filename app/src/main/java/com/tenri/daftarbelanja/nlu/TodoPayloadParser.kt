package com.tenri.daftarbelanja.nlu

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

sealed interface ParsedTodoNlu {
    data class Actions(val actions: List<TodoAction>) : ParsedTodoNlu
    data class Clarification(val message: String) : ParsedTodoNlu
    data object Unknown : ParsedTodoNlu
}

sealed interface TodoAction {
    data class Add(val titles: List<String>) : TodoAction

    data class Update(
        val targetName: String? = null,
        val newName: String? = null,
        val isDone: Boolean? = null,
    ) : TodoAction

    data class Delete(
        val targetName: String? = null,
        val allMatches: Boolean = false,
    ) : TodoAction

    data class Search(val targetName: String? = null) : TodoAction

    data object Read : TodoAction
}

@Serializable
private data class TodoPayloadDto(
    val type: String,
    val actions: List<TodoActionDto> = emptyList(),
    val clarification: String? = null,
)

@Serializable
private data class TodoActionDto(
    val type: String,
    val items: List<TodoItemDto> = emptyList(),
    val targetName: String? = null,
    val newName: String? = null,
    val isDone: Boolean? = null,
    val allMatches: Boolean? = null,
)

@Serializable
private data class TodoItemDto(
    val name: String,
)

private val todoJson = Json { ignoreUnknownKeys = true }

fun parseTodoPayload(payload: String): ParsedTodoNlu {
    val normalizedPayload = unwrapMarkdownJson(payload)
    val dto = todoJson.decodeFromString<TodoPayloadDto>(normalizedPayload)
    if (dto.type == "clarification") {
        return ParsedTodoNlu.Clarification(
            dto.clarification?.takeIf { it.isNotBlank() }
                ?: "Perintahnya belum jelas. Bisa diulang dengan cara lain?",
        )
    }
    if (dto.type != "actions") return ParsedTodoNlu.Unknown

    val actions = dto.actions.mapNotNull { action ->
        when (action.type) {
            "add" -> TodoAction.Add(action.items.map { it.name })
            "update" -> TodoAction.Update(
                targetName = action.targetName,
                newName = action.newName,
                isDone = action.isDone,
            )
            "delete" -> TodoAction.Delete(action.targetName, action.allMatches == true)
            "search" -> TodoAction.Search(action.targetName)
            "read" -> TodoAction.Read
            else -> null
        }
    }
    return if (actions.isEmpty()) ParsedTodoNlu.Unknown else ParsedTodoNlu.Actions(actions)
}
