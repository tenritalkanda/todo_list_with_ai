package com.tenri.daftarbelanja.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenAiResponseParserTest {
    @Test
    fun extractsOutputTextFromResponsesApiPayload() {
        val response = """
            {
              "id":"resp_1",
              "output":[
                {"type":"message","content":[{"type":"output_text","text":"{\"type\":\"actions\"}"}]}
              ],
              "usage":{"input_tokens":10,"output_tokens":5,"total_tokens":15}
            }
        """.trimIndent()

        val parsed = parseOpenAiResponse(response)

        assertEquals("{\"type\":\"actions\"}", parsed.outputText)
        assertEquals(15, parsed.totalTokens)
    }

    @Test
    fun returnsNullOutputWhenMessageMissing() {
        val parsed = parseOpenAiResponse("""{"output":[],"usage":{"total_tokens":0}}""")

        assertNull(parsed.outputText)
    }
}
