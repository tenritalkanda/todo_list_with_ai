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

enum class TodoCommandLevel { LISTS, TASKS }

interface TodoNluEngine {
    suspend fun parseTodoCommand(
        transcript: String,
        entryNames: List<String>,
        lastAffectedTitle: String?,
        previousClarification: String? = null,
        level: TodoCommandLevel,
    ): TodoNluInference
}

data class TodoNluInference(
    val parsed: ParsedTodoNlu,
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
) : NluEngine, ReceiptScanEngine, TodoNluEngine {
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
            Jika transkrip jelas bukan tentang barang belanja — misalnya ide, rencana, atau tugas seperti "ingatkan aku nulis blog" — jangan buat aksi apa pun. Keluarkan type unknown dengan clarification singkat yang menyarankan membuka tab Tugas, mis. "Itu kayaknya tugas, bukan barang belanja. Buka tab Tugas dulu ya."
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

    override suspend fun parseTodoCommand(
        transcript: String,
        entryNames: List<String>,
        lastAffectedTitle: String?,
        previousClarification: String?,
        level: TodoCommandLevel,
    ): TodoNluInference = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider() ?: throw IllegalStateException("API key belum diatur")
        val contextWording = when (level) {
            TodoCommandLevel.LISTS -> "daftar tugas (kumpulan tugas, bukan isi satu daftar)"
            TodoCommandLevel.TASKS -> "tugas di dalam satu daftar"
        }
        val doneRule = when (level) {
            TodoCommandLevel.LISTS -> "Daftar tugas tidak punya status selesai — abaikan isDone."
            TodoCommandLevel.TASKS -> "Jika user menandai tugas selesai, gunakan update dengan isDone true. Jika user membatalkan status selesai, gunakan update dengan isDone false."
        }
        val systemPrompt = """
            Kamu mengubah perintah bahasa Indonesia menjadi aksi untuk $contextWording.
            Keluarkan hanya satu object JSON valid tanpa markdown, penjelasan, atau teks tambahan.
            Aksi valid: add, read, search, update, delete.
            Pahami bahasa informal dan sebutan tugas yang tidak persis sama dengan judulnya.
            Jika perintah lanjutan tidak menyebut tugas, gunakan tugas terakhir bila jelas.
            Jika ada pertanyaan klarifikasi sebelumnya dan transkrip sekarang menjawabnya (mis. "dua-duanya", "semua"), gunakan konteks itu untuk langsung membuat aksi. Jangan mengulang pertanyaan yang sama.
            Entri di "Entri saat ini" yang sudah selesai ditandai "(sudah selesai)".
            Jika user bertanya apakah suatu tugas sudah ada atau sudah selesai, gunakan action search dengan targetName judulnya. Jangan gunakan action read.
            $doneRule
            Jika user ingin menghapus beberapa entri yang judulnya sama, atau jawaban klarifikasi menyebut "dua-duanya"/"semua"/"semuanya", gunakan action delete dengan targetName yang dibahas dan allMatches true.
            Jika target ambigu atau maksud tidak pasti, keluarkan type clarification dan jangan buat aksi.
            Pesan clarification harus singkat, natural, dan bahasa Indonesia.
            JSON harus mengikuti schema ini:
            $TODO_COMMAND_SCHEMA
        """.trimIndent()
        val userPrompt = buildString {
            append("Transkrip: ").append(transcript).append('\n')
            append("Entri saat ini: ").append(entryNames.joinToString(", ").ifEmpty { "kosong" }).append('\n')
            append("Entri terakhir yang dibahas: ").append(lastAffectedTitle ?: "tidak ada").append('\n')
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

        val (parsed, totalTokens) = executeChatCompletion(apiKey, payload.toString(), ::parseTodoPayload)
        TodoNluInference(parsed, totalTokens)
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


        const val TODO_COMMAND_SCHEMA = """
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
                        "name":{"type":"string"}
                      },
                      "required":["name"]
                    }
                  },
                  "targetName":{"type":["string","null"]},
                  "newName":{"type":["string","null"]},
                  "isDone":{"type":["boolean","null"]},
                  "allMatches":{"type":["boolean","null"]}
                },
                "required":["type","items","targetName","newName","isDone","allMatches"]
              }
            },
            "clarification":{"type":["string","null"]}
          },
          "required":["type","actions","clarification"]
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
