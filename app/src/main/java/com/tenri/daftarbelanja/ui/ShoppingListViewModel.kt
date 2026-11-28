package com.tenri.daftarbelanja.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.nlu.AudioTranscriptionEngine
import com.tenri.daftarbelanja.nlu.CommandResult
import com.tenri.daftarbelanja.nlu.NluEngine
import com.tenri.daftarbelanja.nlu.ParsedNlu
import com.tenri.daftarbelanja.nlu.ShoppingCommandExecutor
import com.tenri.daftarbelanja.security.ApiKeyStore
import com.tenri.daftarbelanja.security.normalizeOpenAiApiKey
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShoppingListUiState(
    val items: List<ShoppingItemEntity> = emptyList(),
    val isLoading: Boolean = true,
)

data class SttBenchmarkUiState(
    val androidMs: Long? = null,
    val openAiMs: Long? = null,
)

data class CommandUiState(
    val transcript: String? = null,
    val message: String? = null,
    val isProcessing: Boolean = false,
    val isClarification: Boolean = false,
    val latencyMs: Long? = null,
    val totalTokens: Int? = null,
    val sttLatencyMs: Long? = null,
    val sttEngine: String? = null,
)

class ShoppingListViewModel(
    private val repository: ShoppingListRepository,
    private val apiKeyStore: ApiKeyStore,
    private val nluEngine: NluEngine? = null,
    private val audioTranscriptionEngine: AudioTranscriptionEngine? = null,
) : ViewModel() {
    private val commandExecutor = ShoppingCommandExecutor(repository)
    private var lastAffectedName: String? = null

    val uiState: StateFlow<ShoppingListUiState> = repository.observeItems()
        .map { ShoppingListUiState(items = it, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ShoppingListUiState(),
        )

    private val _apiKeyConfigured = MutableStateFlow(false)
    val apiKeyConfigured: StateFlow<Boolean> = _apiKeyConfigured.asStateFlow()

    private val _apiKeyHint = MutableStateFlow<String?>(null)
    val apiKeyHint: StateFlow<String?> = _apiKeyHint.asStateFlow()

    private val _apiKeyError = MutableStateFlow<String?>(null)
    val apiKeyError: StateFlow<String?> = _apiKeyError.asStateFlow()

    private val _commandState = MutableStateFlow(CommandUiState())
    val commandState: StateFlow<CommandUiState> = _commandState.asStateFlow()

    private val _sttBenchmark = MutableStateFlow(SttBenchmarkUiState())
    val sttBenchmark: StateFlow<SttBenchmarkUiState> = _sttBenchmark.asStateFlow()

    init {
        val storedKey = apiKeyStore.readKey()
        _apiKeyConfigured.value = storedKey != null
        _apiKeyHint.value = storedKey?.apiKeyHint()
    }

    fun setBought(item: ShoppingItemEntity, isBought: Boolean) {
        viewModelScope.launch {
            repository.updateItem(item.copy(isBought = isBought))
        }
    }

    fun dismissCommandMessage() {
        _commandState.update { it.copy(message = null) }
    }

    suspend fun transcribeAudio(audioFile: java.io.File): String =
        (audioTranscriptionEngine ?: error("Speech transcription belum tersedia")).transcribe(audioFile).text

    fun processTextCommand(
        rawText: String,
        sttLatencyMs: Long? = null,
        sttEngine: String? = null,
    ) {
        val transcript = rawText.trim()
        if (transcript.isEmpty()) return
        if (!_apiKeyConfigured.value) {
            _commandState.value = CommandUiState(
                transcript = transcript,
                message = "OpenAI API key belum diatur.",
                isClarification = true,
            )
            return
        }
        val engine = nluEngine ?: return

        if (sttLatencyMs != null) {
            _sttBenchmark.update { benchmark ->
                when (sttEngine) {
                    "Android" -> benchmark.copy(androidMs = sttLatencyMs)
                    "OpenAI" -> benchmark.copy(openAiMs = sttLatencyMs)
                    else -> benchmark
                }
            }
        }

        _commandState.update {
            it.copy(transcript = transcript, message = null, isProcessing = true, isClarification = false)
        }
        viewModelScope.launch {
            val startedAt = System.nanoTime()
            val result = runCatching {
                val itemNames = repository.getItems().filterNot { item -> item.isBought }.map { item -> item.name }
                val inference = engine.parseCommand(transcript, itemNames, lastAffectedName)
                when (val parsed = inference.parsed) {
                    is ParsedNlu.Actions -> commandExecutor.execute(parsed.actions, lastAffectedName) to inference.totalTokens
                    is ParsedNlu.Clarification -> CommandResult.Clarification(parsed.message) to inference.totalTokens
                    ParsedNlu.Unknown -> CommandResult.Clarification(
                        "Perintah belum bisa dipahami. Coba sebutkan aksi dan nama barangnya.",
                    ) to inference.totalTokens
                }
            }
            val latencyMs = (System.nanoTime() - startedAt) / 1_000_000

            result.fold(
                onSuccess = { (commandResult, totalTokens) ->
                    if (commandResult is CommandResult.Success) {
                        lastAffectedName = commandResult.lastAffectedName ?: lastAffectedName
                    }
                    _commandState.value = CommandUiState(
                        transcript = transcript,
                        message = commandResult.message,
                        isClarification = commandResult is CommandResult.Clarification,
                        latencyMs = latencyMs,
                        totalTokens = totalTokens,
                        sttLatencyMs = sttLatencyMs,
                        sttEngine = sttEngine,
                    )
                },
                onFailure = { error ->
                    _commandState.value = CommandUiState(
                        transcript = transcript,
                        message = error.userMessage(),
                        isClarification = true,
                        latencyMs = latencyMs,
                        sttLatencyMs = sttLatencyMs,
                        sttEngine = sttEngine,
                    )
                },
            )
        }
    }

    fun saveApiKey(rawKey: String): Boolean {
        val normalizedKey = normalizeOpenAiApiKey(rawKey)
        if (normalizedKey == null) {
            _apiKeyError.value = "API key terlalu pendek atau tidak valid."
            return false
        }

        return runCatching { apiKeyStore.saveKey(normalizedKey) }
            .fold(
                onSuccess = {
                    _apiKeyConfigured.value = true
                    _apiKeyHint.value = normalizedKey.apiKeyHint()
                    _apiKeyError.value = null
                    true
                },
                onFailure = {
                    _apiKeyError.value = "API key gagal disimpan. Coba lagi."
                    false
                },
            )
    }

    fun clearApiKey() {
        runCatching { apiKeyStore.clear() }
        _apiKeyConfigured.value = false
        _apiKeyHint.value = null
        _apiKeyError.value = null
    }

    private fun Throwable.userMessage(): String = when {
        this is IOException -> "Tidak bisa terhubung ke OpenAI. Cek koneksi internet."
        message?.contains("HTTP 401") == true -> "OpenAI API key tidak valid atau tidak aktif."
        message?.contains("HTTP 429") == true -> "Limit OpenAI sedang penuh. Coba lagi sebentar lagi."
        else -> "Perintah gagal diproses. Coba lagi."
    }

    private fun String.apiKeyHint(): String = "••••${takeLast(4)}"

    companion object {
        fun factory(
            repository: ShoppingListRepository,
            apiKeyStore: ApiKeyStore,
            nluEngine: NluEngine? = null,
            audioTranscriptionEngine: AudioTranscriptionEngine? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ShoppingListViewModel(repository, apiKeyStore, nluEngine, audioTranscriptionEngine) }
        }
    }
}
