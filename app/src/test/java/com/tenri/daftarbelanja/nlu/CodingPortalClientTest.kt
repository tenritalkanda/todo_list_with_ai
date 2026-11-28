package com.tenri.daftarbelanja.nlu

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodingPortalClientTest {
    @Test
    fun parseCommandPostsChatCompletionToCodingPortal() = runTest {
        val nluPayload = """
            {
              "type":"actions",
              "actions":[
                {
                  "type":"add",
                  "items":[{"name":"jeruk","quantity":2.0,"unit":"kg"}],
                  "targetName":null,
                  "newName":null,
                  "quantity":null,
                  "unit":null,
                  "isBought":null
                }
              ],
              "clarification":null
            }
        """.trimIndent()
        val interceptor = CaptureInterceptor(
            """
            {
              "choices":[{"message":{"role":"assistant","content":${kotlinx.serialization.json.Json.encodeToString(nluPayload)}}}],
              "usage":{"total_tokens":42}
            }
            """.trimIndent(),
        )
        val client = CodingPortalClient(
            apiKeyProvider = { "ppe-sk-test-key" },
            httpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
        )

        val result = client.parseCommand("tambah jeruk 2 kg", emptyList(), null)

        val request = interceptor.request!!
        assertEquals("POST", request.method)
        assertEquals("https://coding-portal.premiumportal.id/api/v1/chat/completions", request.url.toString())
        assertEquals("Bearer ppe-sk-test-key", request.header("Authorization"))

        val payload = kotlinx.serialization.json.Json.parseToJsonElement(interceptor.body!!).jsonObject
        assertEquals("deepseek-v4.1-flash", payload.getValue("model").jsonPrimitive.content)
        val messages = payload.getValue("messages").jsonArray
        assertEquals("system", messages[0].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals("user", messages[1].jsonObject.getValue("role").jsonPrimitive.content)
        assertTrue(messages[1].jsonObject.getValue("content").jsonPrimitive.content.contains("tambah jeruk 2 kg"))
        assertEquals(42, result.totalTokens)
        assertTrue(result.parsed is ParsedNlu.Actions)
    }

    private class CaptureInterceptor(responsePayload: String) : Interceptor {
        private val responseBody = responsePayload.toResponseBody("application/json".toMediaType())
        var request: Request? = null
            private set
        var body: String? = null
            private set

        override fun intercept(chain: Interceptor.Chain): Response {
            val originalRequest = chain.request()
            request = originalRequest
            body = originalRequest.body?.let { requestBody ->
                val buffer = Buffer()
                requestBody.writeTo(buffer)
                buffer.readUtf8()
            }
            return Response.Builder()
                .request(originalRequest)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(responseBody)
                .build()
        }
    }
}
