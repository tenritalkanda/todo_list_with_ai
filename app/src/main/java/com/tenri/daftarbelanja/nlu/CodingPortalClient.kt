package com.tenri.daftarbelanja.nlu

import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

interface NluEngine {
    suspend fun parseCommand(
        transcript: String,
        itemNames: List<String>,
        lastAffectedName: String?,
        previousClarification: String? = null,
    ): NluInference
}

data class NluInference(
    val parsed: ParsedNlu,
    val totalTokens: Int?,
)

interface ReceiptScanEngine {
    suspend fun scanReceipt(imageBytes: ByteArray, mimeType: String = "image/jpeg"): ReceiptScanInference
}

data class ReceiptScanInference(
    val scan: ReceiptScanResult,
    val totalTokens: Int?,
)

/**
 * Client HTTP ke Coding Portal. Request/response dicatat ke [AiDebugStore]
 * untuk debug viewer di pengaturan — Authorization header tidak ikut dicatat.
 */
class CodingPortalClient(
    private val apiKeyProvider: () -> String?,
    private val httpClient: OkHttpClient = OkHttpClient(),
    private val debugStore: AiDebugStore? = null,
) : NluEngine, ReceiptScanEngine {
    override suspend fun parseCommand(
        transcript: String,
        itemNames: List<String>,
        lastAffectedName: String?,
        previousClarification: String?,
    ): NluInference = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider() ?: throw IllegalStateException("API key belum diatur")
        val systemPrompt = """
            Kamu mengubah perintah bahasa Indonesia menjadi aksi daftar belanja.
            Keluarkan hanya satu object JSON valid tanpa markdown, penjelasan, atau teks tambahan.
            Aksi valid: add, read, search, update, delete.
            Pahami bahasa informal, angka dalam kata, dan satuan umum seperti kg, gram, liter, ml, butir, rak, bungkus, pack, botol.
            Jika perintah lanjutan tidak menyebut barang, gunakan barang terakhir bila jelas.
            Jika ada pertanyaan klarifikasi sebelumnya dan transkrip sekarang menjawabnya (mis. "dua-duanya", "semua", "yang dua kilo"), gunakan konteks itu untuk langsung membuat aksi. Jangan mengulang pertanyaan yang sama.
            Barang di "Barang saat ini" yang sudah dibeli ditandai "(sudah dibeli)".
            Jika user bertanya apakah suatu barang sudah ada di daftar atau sudah dibeli (mis. "jeruk udah ada belum?", "susu udah dibeli belum?"), gunakan action search dengan targetName nama barang. Jangan gunakan action read.
            Jika user ingin menandai barang sudah dibeli, gunakan update dengan targetName barang itu dan isBought true.
            Jika user ingin membatalkan status dibeli (mis. "balikin", "belum dibeli ternyata", "batal", "uncheck"), gunakan update dengan targetName barang itu dan isBought false. Jangan pakai add untuk barang yang sudah ada, baik belum maupun sudah dibeli.
            Jika user ingin menghapus beberapa barang yang namanya sama, atau jawaban klarifikasi menyebut "dua-duanya"/"semua"/"semuanya", gunakan action delete dengan targetName yang dibahas dan allMatches true.
            Jika user menyebut jumlah, baik angka maupun kata (satu, dua, setengah, dst.), isi quantity. Jangan biarkan quantity null untuk permintaan tambah yang menyebut jumlah.
            Jika transkrip hanya berisi jumlah tanpa nama barang, gunakan update untuk barang terakhir dengan quantity tersebut.
            Jika target ambigu atau maksud tidak pasti, keluarkan type clarification dan jangan buat aksi.
            Pesan clarification harus singkat, natural, dan bahasa Indonesia.
            JSON harus mengikuti schema ini:
            $COMMAND_SCHEMA
        """.trimIndent()
        val userPrompt = buildString {
            append("Transkrip: ").append(transcript).append('\n')
            append("Barang saat ini: ").append(itemNames.joinToString(", ").ifEmpty { "kosong" }).append('\n')
            append("Barang terakhir yang dibahas: ").append(lastAffectedName ?: "tidak ada").append('\n')
            append("Pertanyaan klarifikasi sebelumnya: ").append(previousClarification ?: "tidak ada")
        }
        val payload = buildJsonObject {
            put("model", MODEL_ID)
            put("stream", false)
            putJsonArray("messages") {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            }
        }

        val (parsed, totalTokens) = executeChatCompletion(apiKey, payload.toString(), ::parseNluPayload)
        NluInference(parsed, totalTokens)
    }

    override suspend fun scanReceipt(
        imageBytes: ByteArray,
        mimeType: String,
    ): ReceiptScanInference = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider() ?: throw IllegalStateException("API key belum diatur")
        val systemPrompt = """
            Kamu membaca foto struk belanja Indonesia. Keluarkan hanya satu object JSON valid tanpa markdown, penjelasan, atau teks tambahan.
            Baca nama item persis seperti di struk, quantity, harga satuan, harga total, diskon, total belanja, tunai, dan kembalian.
            Harga dalam rupiah sebagai number tanpa titik ribuan. Jika nilai tidak terbaca, isi null.
            JSON harus mengikuti schema ini:
            $RECEIPT_SCHEMA
        """.trimIndent()
        val image64 = Base64.getEncoder().encodeToString(imageBytes)
        val payload = buildJsonObject {
            put("model", MODEL_ID)
            put("stream", false)
            putJsonArray("messages") {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", "Ekstrak struk pada gambar ini sesuai schema.")
                        })
                        add(buildJsonObject {
                            put("type", "image_url")
                            putJsonObject("image_url") {
                                put("url", "data:$mimeType;base64,$image64")
                            }
                        })
                    }
                })
            }
        }

        val (scan, totalTokens) = executeChatCompletion(apiKey, payload.toString(), ::parseReceiptScanPayload)
        ReceiptScanInference(scan, totalTokens)
    }

    // Parsing output ikut di dalam try supaya response AI yang tidak valid
    // juga tercatat di debug store, bukan cuma error jaringan.
    private fun <T> executeChatCompletion(
        apiKey: String,
        payloadJson: String,
        parseOutput: (String) -> T,
    ): Pair<T, Int?> {
        debugStore?.recordRequest(payloadJson)
        try {
            val body = postJson(CHAT_COMPLETIONS_URL, apiKey, payloadJson)
            debugStore?.recordResponse(body)
            val response = parseChatCompletionResponse(body)
            val output = response.outputText ?: throw IllegalStateException("Coding Portal tidak mengembalikan output")
            return parseOutput(output) to response.totalTokens
        } catch (error: Exception) {
            debugStore?.recordError(error.message ?: error.javaClass.simpleName)
            throw error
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
            val body = response.body.string()
            if (!response.isSuccessful) {
                debugStore?.recordResponse(body)
                throw IllegalStateException("Coding Portal error HTTP ${response.code}")
            }
            return body
        }
    }

    private companion object {
        const val MODEL_ID = "deepseek-v4.1-flash"
        const val CHAT_COMPLETIONS_URL = "https://coding-portal.premiumportal.id/api/v1/chat/completions"

        const val RECEIPT_SCHEMA = """
        {
          "type":"object",
          "additionalProperties":false,
          "properties":{
            "store":{"type":["string","null"]},
            "date":{"type":["string","null"]},
            "items":{
              "type":"array",
              "items":{
                "type":"object",
                "additionalProperties":false,
                "properties":{
                  "name":{"type":"string"},
                  "quantity":{"type":["number","null"]},
                  "unit":{"type":["string","null"]},
                  "unit_price":{"type":["number","null"]},
                  "total_price":{"type":["number","null"]}
                },
                "required":["name","quantity","unit","unit_price","total_price"]
              }
            },
            "total_item":{"type":["number","null"]},
            "total_discount":{"type":["number","null"]},
            "total_shopping":{"type":["number","null"]},
            "cash":{"type":["number","null"]},
            "change":{"type":["number","null"]}
          },
          "required":["store","date","items","total_item","total_discount","total_shopping","cash","change"]
        }
        """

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
                  "type":{"type":"string","enum":["add","read","search","update","delete"]},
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
                  "isBought":{"type":["boolean","null"]},
                  "allMatches":{"type":["boolean","null"]}
                },
                "required":["type","items","targetName","newName","quantity","unit","isBought","allMatches"]
              }
            },
            "clarification":{"type":["string","null"]}
          },
          "required":["type","actions","clarification"]
        }
        """
    }
}
