package com.tenri.daftarbelanja.nlu

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

interface NluEngine {
    suspend fun parseCommand(
        transcript: String,
        itemNames: List<String>,
        lastAffectedName: String?,
    ): NluInference
}

data class NluInference(
    val parsed: ParsedNlu,
    val totalTokens: Int?,
)

interface AudioTranscriptionEngine {
    suspend fun transcribe(audioFile: File): TranscriptionInference
}

data class TranscriptionInference(
    val text: String,
)

class OpenAiClient(
    private val apiKeyProvider: () -> String?,
    private val httpClient: OkHttpClient = OkHttpClient(),
) : NluEngine, AudioTranscriptionEngine {
    override suspend fun parseCommand(
        transcript: String,
        itemNames: List<String>,
        lastAffectedName: String?,
    ): NluInference = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider() ?: throw IllegalStateException("API key belum diatur")
        val systemPrompt = """
            Kamu mengubah perintah bahasa Indonesia menjadi aksi daftar belanja.
            Keluarkan hanya JSON sesuai schema. Jangan menjawab di luar schema.
            Aksi valid: add, read, update, delete.
            Pahami bahasa informal, angka dalam kata, dan satuan umum seperti kg, gram, liter, ml, butir, rak, bungkus, pack, botol.
            Jika perintah lanjutan tidak menyebut barang, gunakan barang terakhir bila jelas.
            Jika target ambigu atau maksud tidak pasti, keluarkan type clarification dan jangan buat aksi.
            Pesan clarification harus singkat, natural, dan bahasa Indonesia.
        """.trimIndent()
        val userPrompt = buildString {
            append("Transkrip: ").append(transcript).append('\n')
            append("Barang saat ini: ").append(itemNames.joinToString(", ").ifEmpty { "kosong" }).append('\n')
            append("Barang terakhir yang dibahas: ").append(lastAffectedName ?: "tidak ada")
        }
        val schema = Json.parseToJsonElement(COMMAND_SCHEMA)
        val payload = buildJsonObject {
            put("model", "gpt-6-luna")
            put("store", false)
            putJsonObject("reasoning") { put("effort", "low") }
            putJsonArray("input") {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }
            putJsonObject("text") {
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("name", "shopping_command")
                    put("strict", true)
                    put("schema", schema)
                }
            }
        }

        val body = postJson(RESPONSES_URL, apiKey, payload.toString())
        val openAiResponse = parseOpenAiResponse(body)
        val output = openAiResponse.outputText ?: throw IllegalStateException("OpenAI tidak mengembalikan output")
        NluInference(parseNluPayload(output), openAiResponse.totalTokens)
    }

    override suspend fun transcribe(audioFile: File): TranscriptionInference = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider() ?: throw IllegalStateException("API key belum diatur")
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", "gpt-transcribe")
            .addFormDataPart("languages[]", "id")
            .addFormDataPart("prompt", "Perintah daftar belanja bahasa Indonesia, misalnya tambah, ubah, hapus, lihat barang beserta jumlah dan satuan.")
            .addFormDataPart(
                "file",
                audioFile.name,
                audioFile.asRequestBody("audio/mp4".toMediaType()),
            )
            .build()
        val request = Request.Builder()
            .url(TRANSCRIPTIONS_URL)
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("OpenAI transcription error HTTP ${response.code}")
            val json = Json.parseToJsonElement(responseBody)
            val text = json.jsonObject["text"]?.jsonPrimitive?.content.orEmpty()
            if (text.isBlank()) throw IllegalStateException("Transkripsi kosong")
            TranscriptionInference(text)
        }
    }

    private fun postJson(url: String, apiKey: String, payload: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("OpenAI error HTTP ${response.code}")
            return body
        }
    }

    private companion object {
        const val RESPONSES_URL = "https://api.openai.com/v1/responses"
        const val TRANSCRIPTIONS_URL = "https://api.openai.com/v1/audio/transcriptions"

        const val COMMAND_SCHEMA = """
        {
          "type":"object",
          "additionalProperties":false,
          "properties":{
            "type":{"type":"string","enum":["actions","clarification","unknown"]},
            "actions":{
              "type":"array",
              "items":{
                "type":"object",
                "additionalProperties":false,
                "properties":{
                  "type":{"type":"string","enum":["add","read","update","delete"]},
                  "items":{
                    "type":"array",
                    "items":{
                      "type":"object",
                      "additionalProperties":false,
                      "properties":{
                        "name":{"type":"string"},
                        "quantity":{"type":["number","null"]},
                        "unit":{"type":["string","null"]}
                      },
                      "required":["name","quantity","unit"]
                    }
                  },
                  "targetName":{"type":["string","null"]},
                  "newName":{"type":["string","null"]},
                  "quantity":{"type":["number","null"]},
                  "unit":{"type":["string","null"]},
                  "isBought":{"type":["boolean","null"]}
                },
                "required":["type","items","targetName","newName","quantity","unit","isBought"]
              }
            },
            "clarification":{"type":["string","null"]}
          },
          "required":["type","actions","clarification"]
        }
        """
    }
}
