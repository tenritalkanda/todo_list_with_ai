package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NluPayloadParserTest {

    @Test
    fun parsesMarkdownFencedJsonPayload() {
        val payload = """
            ```json
            {
              "type": "clarification",
              "actions": [],
              "clarification": "Barang mana yang dimaksud?"
            }
            ```
        """.trimIndent()

        val result = parseNluPayload(payload)

        assertTrue(result is ParsedNlu.Clarification)
        assertEquals("Barang mana yang dimaksud?", (result as ParsedNlu.Clarification).message)
    }

    @Test
    fun parsesMultiItemAddAction() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "add",
                  "items": [
                    {"name":"beras","quantity":5.0,"unit":"kg"},
                    {"name":"telur","quantity":1.0,"unit":"rak"}
                  ],
                  "targetName": null,
                  "newName": null,
                  "quantity": null,
                  "unit": null,
                  "isBought": null
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val result = parseNluPayload(payload)

        val actions = (result as ParsedNlu.Actions).actions
        val add = actions.single() as ShoppingAction.Add
        assertEquals(2, add.items.size)
        assertEquals("beras", add.items[0].name)
        assertEquals(5.0, add.items[0].quantity)
    }

    @Test
    fun parsesContextualUpdateAction() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "update",
                  "items": [],
                  "targetName": null,
                  "newName": null,
                  "quantity": 3.0,
                  "unit": "kg",
                  "isBought": null
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val result = parseNluPayload(payload)

        val update = ((result as ParsedNlu.Actions).actions.single() as ShoppingAction.Update)
        assertEquals(null, update.targetName)
        assertEquals(3.0, update.quantity)
    }

    @Test
    fun parsesClarification() {
        val result = parseNluPayload("""{"type":"clarification","actions":[],"clarification":"Barang mana yang dimaksud?"}""")

        assertTrue(result is ParsedNlu.Clarification)
        assertEquals("Barang mana yang dimaksud?", (result as ParsedNlu.Clarification).message)
    }

    @Test
    fun parsesDeleteAllMatches() {
        val payload = """
            {
              "type": "actions",
              "actions": [
                {
                  "type": "delete",
                  "items": [],
                  "targetName": "jeruk",
                  "newName": null,
                  "quantity": null,
                  "unit": null,
                  "isBought": null,
                  "allMatches": true
                }
              ],
              "clarification": null
            }
        """.trimIndent()

        val delete = ((parseNluPayload(payload) as ParsedNlu.Actions).actions.single() as ShoppingAction.Delete)

        assertEquals("jeruk", delete.targetName)
        assertTrue(delete.allMatches)
    }

    @Test
    fun parsesSearchAction() {
        val payload = """
            {"type":"actions","actions":[{"type":"search","items":[],"targetName":"jeruk","newName":null,"quantity":null,"unit":null,"isBought":null,"allMatches":null}],"clarification":null}
        """.trimIndent()

        val search = ((parseNluPayload(payload) as ParsedNlu.Actions).actions.single() as ShoppingAction.Search)

        assertEquals("jeruk", search.targetName)
    }

    @Test
    fun unknownPayloadBecomesUnknown() {
        val result = parseNluPayload("""{"type":"unknown","actions":[],"clarification":null}""")

        assertTrue(result is ParsedNlu.Unknown)
    }
    @Test
    fun unknownTypeWithClarificationMessageSurfacesTheMessage() {
        val payload = """
            {
              "type": "unknown",
              "actions": [],
              "clarification": "Itu kayaknya tugas, bukan barang belanja. Buka tab Tugas dulu ya."
            }
        """.trimIndent()

        val result = parseNluPayload(payload)

        assertTrue(result is ParsedNlu.Clarification)
        assertEquals(
            "Itu kayaknya tugas, bukan barang belanja. Buka tab Tugas dulu ya.",
            (result as ParsedNlu.Clarification).message,
        )
    }
}
