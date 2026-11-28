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
import org.junit.Assert.assertFalse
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
        val responsePayload = """
            {
              "choices":[{"message":{"role":"assistant","content":${kotlinx.serialization.json.Json.encodeToString(nluPayload)}}}],
              "usage":{"total_tokens":42}
            }
        """.trimIndent()
        val interceptor = CaptureInterceptor(responsePayload)
        val debugStore = AiDebugStore()
        val client = CodingPortalClient(
            apiKeyProvider = { "ppe-sk-test-key" },
            httpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
            debugStore = debugStore,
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

        val exchange = debugStore.lastExchange.value!!
        assertEquals(interceptor.body, exchange.requestJson)
        assertEquals(responsePayload, exchange.responseJson)
        assertFalse(exchange.requestJson.contains("ppe-sk-test-key"))
    }

    @Test
    fun debugStorePreservesResponseWhenOutputCannotBeParsed() = runTest {
        val responsePayload = """
            {
              "choices":[{"message":{"role":"assistant","content":"bukan json"}}],
              "usage":{"total_tokens":7}
            }
        """.trimIndent()
        val interceptor = CaptureInterceptor(responsePayload)
        val debugStore = AiDebugStore()
        val client = CodingPortalClient(
            apiKeyProvider = { "ppe-sk-test-key" },
            httpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
            debugStore = debugStore,
        )

        val result = runCatching { client.parseCommand("tambah jeruk", emptyList(), null) }

        assertTrue(result.isFailure)
        val exchange = debugStore.lastExchange.value!!
        assertEquals(responsePayload, exchange.responseJson)
        assertTrue(exchange.errorMessage!!.isNotBlank())
    }

    @Test
    fun debugStorePreservesErrorResponseBody() = runTest {
        val responsePayload = """{"error":{"message":"model tidak tersedia"}}"""
        val interceptor = CaptureInterceptor(responsePayload, code = 400)
        val debugStore = AiDebugStore()
        val client = CodingPortalClient(
            apiKeyProvider = { "ppe-sk-test-key" },
            httpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
            debugStore = debugStore,
        )

        val result = runCatching { client.parseCommand("tambah jeruk", emptyList(), null) }

        assertTrue(result.isFailure)
        val exchange = debugStore.lastExchange.value!!
        assertEquals(responsePayload, exchange.responseJson)
        assertEquals("Coding Portal error HTTP 400", exchange.errorMessage)
    }


    @Test
    fun scanReceiptPostsImageContentPartToCodingPortal() = runTest {
        val scanPayload = """
            {
              "store":"Alfamart",
              "date":"10-01-2026",
              "items":[{"name":"CHITATO SP P65G","quantity":1,"unit":null,"unit_price":12900,"total_price":12900}],
              "total_item":1,
              "total_discount":0,
              "total_shopping":12900,
              "cash":15000,
              "change":2100
            }
        """.trimIndent()
        val responsePayload = """
            {
              "choices":[{"message":{"role":"assistant","content":${kotlinx.serialization.json.Json.encodeToString(scanPayload)}}}],
              "usage":{"total_tokens":123}
            }
        """.trimIndent()
        val interceptor = CaptureInterceptor(responsePayload)
        val debugStore = AiDebugStore()
        val client = CodingPortalClient(
            apiKeyProvider = { "ppe-sk-test-key" },
            httpClient = OkHttpClient.Builder().addInterceptor(interceptor).build(),
            debugStore = debugStore,
        )

        val result = client.scanReceipt(byteArrayOf(1, 2, 3), mimeType = "image/jpeg")

        val payload = kotlinx.serialization.json.Json.parseToJsonElement(interceptor.body!!).jsonObject
        assertEquals("deepseek-v4.1-flash", payload.getValue("model").jsonPrimitive.content)
        val userMessage = payload.getValue("messages").jsonArray[1].jsonObject
        val content = userMessage.getValue("content").jsonArray
        assertEquals("text", content[0].jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals("image_url", content[1].jsonObject.getValue("type").jsonPrimitive.content)
        assertEquals(
            "data:image/jpeg;base64,AQID",
            content[1].jsonObject.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content,
        )
        assertEquals("Alfamart", result.scan.store)
        assertEquals(12900L, result.scan.items.single().unitPrice)
        assertEquals(123, result.totalTokens)
        assertEquals(responsePayload, debugStore.lastExchange.value!!.responseJson)
    }

    private class CaptureInterceptor(responsePayload: String, private val code: Int = 200) : Interceptor {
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
                .code(code)
                .message(if (code == 200) "OK" else "ERROR")
                .body(responseBody)
                .build()
        }
    }
}
