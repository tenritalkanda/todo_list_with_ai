package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoPayloadParserTest {

    @Test
    fun parsesMultiItemAddAction() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "add",
                  "items": [
                    {"name":"cuci piring"},
                    {"name":"buang sampah"}
                  ],
                  "targetName": null,
                  "newName": null,
                  "isDone": null,
                  "allMatches": null
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val result = parseTodoPayload(payload)

        val actions = (result as ParsedTodoNlu.Actions).actions
        val add = actions.single() as TodoAction.Add
        assertEquals(listOf("cuci piring", "buang sampah"), add.titles)
    }

    @Test
    fun parsesDoneUpdateAction() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "update",
                  "items": [],
                  "targetName": "cuci piring",
                  "newName": null,
                  "isDone": true,
                  "allMatches": null
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val result = parseTodoPayload(payload)

        val update = (result as ParsedTodoNlu.Actions).actions.single() as TodoAction.Update
        assertEquals("cuci piring", update.targetName)
        assertEquals(true, update.isDone)
        assertNull(update.newName)
    }

    @Test
    fun parsesRenameAndDeleteAllActions() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "update",
                  "items": [],
                  "targetName": "cuci piring",
                  "newName": "cuci piring dapur",
                  "isDone": null,
                  "allMatches": null
                },
                {
                  "type": "delete",
                  "items": [],
                  "targetName": "buang sampah",
                  "newName": null,
                  "isDone": null,
                  "allMatches": true
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val result = parseTodoPayload(payload)

        val actions = (result as ParsedTodoNlu.Actions).actions
        assertEquals("cuci piring dapur", (actions[0] as TodoAction.Update).newName)
        val delete = actions[1] as TodoAction.Delete
        assertEquals("buang sampah", delete.targetName)
        assertTrue(delete.allMatches)
    }

    @Test
    fun parsesClarificationAndReadAndSearch() {
        val clarification = parseTodoPayload("""{"type":"clarification","actions":[],"clarification":"Tugas mana?"}""")
        assertEquals("Tugas mana?", (clarification as ParsedTodoNlu.Clarification).message)

        val read = parseTodoPayload(
            """{"type":"actions","actions":[{"type":"read","items":[],"targetName":null,"newName":null,"isDone":null,"allMatches":null}],"clarification":null}""",
        )
        assertTrue((read as ParsedTodoNlu.Actions).actions.single() is TodoAction.Read)

        val search = parseTodoPayload(
            """{"type":"actions","actions":[{"type":"search","items":[],"targetName":"invoice","newName":null,"isDone":null,"allMatches":null}],"clarification":null}""",
        )
        assertEquals("invoice", ((search as ParsedTodoNlu.Actions).actions.single() as TodoAction.Search).targetName)
    }

    @Test
    fun unknownTypeReturnsUnknown() {
        val result = parseTodoPayload("""{"type":"unknown","actions":[],"clarification":null}""")

        assertTrue(result is ParsedTodoNlu.Unknown)
    }

    @Test
    fun markdownFencedPayloadIsUnwrapped() {
        val payload = """
            ```json
            {"type":"clarification","actions":[],"clarification":"Maksudnya apa?"}
            ```
        """.trimIndent()

        assertEquals("Maksudnya apa?", (parseTodoPayload(payload) as ParsedTodoNlu.Clarification).message)
    }
}
