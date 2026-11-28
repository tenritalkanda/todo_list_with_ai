package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenAiResponseParserTest {
    @Test
    fun extractsOutputTextFromChatCompletionPayload() {
        val response = """
            {
              "id":"chatcmpl_1",
              "choices":[
                {
                  "index":0,
                  "message":{"role":"assistant","content":"{\"type\":\"actions\"}"},
                  "finish_reason":"stop"
                }
              ],
              "usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}
            }
        """.trimIndent()

        val parsed = parseChatCompletionResponse(response)

        assertEquals("{\"type\":\"actions\"}", parsed.outputText)
        assertEquals(15, parsed.totalTokens)
    }

    @Test
    fun returnsNullOutputWhenMessageMissing() {
        val parsed = parseChatCompletionResponse("""{"choices":[],"usage":{"total_tokens":0}}""")

        assertNull(parsed.outputText)
    }
}
