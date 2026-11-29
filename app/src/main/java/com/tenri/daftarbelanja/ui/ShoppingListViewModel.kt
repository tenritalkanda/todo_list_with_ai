package com.tenri.daftarbelanja.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenri.daftarbelanja.data.ReceiptEntity
import com.tenri.daftarbelanja.data.ReceiptItemEntity
import com.tenri.daftarbelanja.data.ReceiptRepository
import com.tenri.daftarbelanja.data.ReceiptWithItems
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.nlu.AiDebugExchange
import com.tenri.daftarbelanja.nlu.AiDebugStore
import com.tenri.daftarbelanja.nlu.CommandResult
import com.tenri.daftarbelanja.nlu.MapsCommand
import com.tenri.daftarbelanja.nlu.MapsCommandParser
import com.tenri.daftarbelanja.nlu.NluEngine
import com.tenri.daftarbelanja.nlu.ParsedNlu
import com.tenri.daftarbelanja.nlu.ReceiptScanEngine
import com.tenri.daftarbelanja.nlu.ShoppingCommandExecutor
import com.tenri.daftarbelanja.security.ApiKeyStore
import com.tenri.daftarbelanja.security.normalizeCodingPortalApiKey
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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

data class CommandUiState(
    val transcript: String? = null,
    val message: String? = null,
    val isProcessing: Boolean = false,
    val isClarification: Boolean = false,
    val latencyMs: Long? = null,
    val totalTokens: Int? = null,
    val sttLatencyMs: Long? = null,
    val sttEngine: String? = null,
    val mapsUrl: String? = null,
)

class ShoppingListViewModel(
    private val repository: ShoppingListRepository,
    private val apiKeyStore: ApiKeyStore,
    private val nluEngine: NluEngine? = null,
    private val aiDebugStore: AiDebugStore = AiDebugStore(),
    private val themeStore: ThemeStore? = null,
    private val receiptRepository: ReceiptRepository? = null,
    private val receiptScanEngine: ReceiptScanEngine? = null,
) : ViewModel() {
    private val commandExecutor = ShoppingCommandExecutor(repository)
    private var lastAffectedName: String? = null
    private var previousClarification: String? = null

    val uiState: StateFlow<ShoppingListUiState> = repository.observeItems()
        .map { items ->
            ShoppingListUiState(
                items = items.sortedWith(
                    compareBy<ShoppingItemEntity> { it.isBought }.thenBy { it.normalizedName },
                ),
                isLoading = false,
            )
        }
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

    private val _themeMode = MutableStateFlow(themeStore?.read() ?: ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    val receiptHistory: StateFlow<List<ReceiptWithItems>> = (
        receiptRepository?.observeReceiptsWithItems() ?: flowOf(emptyList())
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val aiDebugExchange: StateFlow<AiDebugExchange?> = aiDebugStore.lastExchange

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

    fun deleteItem(item: ShoppingItemEntity) {
        viewModelScope.launch {
            repository.deleteItem(item.id)
        }
    }

    fun addItem(name: String, quantity: Double?, unit: String?) {
        viewModelScope.launch {
            repository.addItem(name, quantity, unit)
        }
    }

    fun editItem(item: ShoppingItemEntity, name: String, quantity: Double?, unit: String?) {
        viewModelScope.launch {
            repository.updateItem(item.copy(name = name, quantity = quantity, unit = unit))
        }
    }

    fun dismissCommandMessage() {
        _commandState.update { it.copy(message = null) }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        themeStore?.write(mode)
    }

    fun processTextCommand(
        rawText: String,
        sttLatencyMs: Long? = null,
        sttEngine: String? = null,
    ) {
        val transcript = rawText.trim()
        if (transcript.isEmpty()) return
        MapsCommandParser.parse(transcript)?.let { maps ->
            _commandState.value = CommandUiState(
                transcript = transcript,
                message = maps.feedbackMessage(),
                mapsUrl = maps.url(),
            )
            return
        }
        if (!_apiKeyConfigured.value) {
            _commandState.value = CommandUiState(
                transcript = transcript,
                message = "Coding Portal API key belum diatur.",
                isClarification = true,
            )
            return
        }
        val engine = nluEngine ?: return
        val clarificationContext = previousClarification

        _commandState.update {
            it.copy(transcript = transcript, message = null, isProcessing = true, isClarification = false)
        }
        viewModelScope.launch {
            val startedAt = System.nanoTime()
            val result = runCatching {
                val itemNames = repository.getItems().map { item ->
                    if (item.isBought) "${item.name} (sudah dibeli)" else item.name
                }
                val inference = engine.parseCommand(
                    transcript,
                    itemNames,
                    lastAffectedName,
                    clarificationContext,
                )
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
                    previousClarification = (commandResult as? CommandResult.Clarification)?.message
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

    fun processMapsCommand(rawText: String) {
        val transcript = rawText.trim()
        if (transcript.isEmpty()) return
        val maps = MapsCommandParser.parse(transcript)
        _commandState.value = if (maps != null) {
            CommandUiState(
                transcript = transcript,
                message = maps.feedbackMessage(),
                mapsUrl = maps.url(),
            )
        } else {
            CommandUiState(
                transcript = transcript,
                message = "Itu bukan perintah Maps. Coba \"arahkan ke …\" atau \"cari … terdekat\".",
                isClarification = true,
            )
        }
    }

    fun consumeMapsRequest() {
        _commandState.update { it.copy(mapsUrl = null) }
    }

    fun scanReceipt(imageBytes: ByteArray, mimeType: String = "image/jpeg") {
        if (imageBytes.isEmpty()) return
        if (!_apiKeyConfigured.value) {
            _commandState.value = CommandUiState(
                message = "Coding Portal API key belum diatur.",
                isClarification = true,
            )
            return
        }
        val scanEngine = receiptScanEngine ?: return
        val receipts = receiptRepository ?: return

        _commandState.update {
            it.copy(message = null, isProcessing = true, isClarification = false)
        }
        viewModelScope.launch {
            val startedAt = System.nanoTime()
            val result = runCatching {
                val inference = scanEngine.scanReceipt(imageBytes, mimeType)
                val scan = inference.scan
                val receipt = ReceiptEntity(
                    storeName = scan.store,
                    receiptDate = scan.date,
                    totalItems = scan.totalItems,
                    totalDiscount = scan.totalDiscount,
                    totalShopping = scan.totalShopping,
                    cash = scan.cash,
                    change = scan.change,
                    createdAt = 0,
                )
                val items = scan.items.map { item ->
                    ReceiptItemEntity(
                        receiptId = 0,
                        name = item.name,
                        quantity = item.quantity,
                        unit = item.unit,
                        unitPrice = item.unitPrice,
                        totalPrice = item.totalPrice,
                    )
                }
                receipts.saveReceipt(receipt, items)
                scan to inference.totalTokens
            }
            val latencyMs = (System.nanoTime() - startedAt) / 1_000_000

            result.fold(
                onSuccess = { (scan, totalTokens) ->
                    val storePart = scan.store?.takeIf { it.isNotBlank() }?.let { " dari $it" }.orEmpty()
                    _commandState.value = CommandUiState(
                        message = "${scan.items.size} item struk$storePart tersimpan di history.",
                        latencyMs = latencyMs,
                        totalTokens = totalTokens,
                    )
                },
                onFailure = { error ->
                    _commandState.value = CommandUiState(
                        message = error.scanUserMessage(),
                        isClarification = true,
                        latencyMs = latencyMs,
                    )
                },
            )
        }
    }

    fun saveApiKey(rawKey: String): Boolean {
        val normalizedKey = normalizeCodingPortalApiKey(rawKey)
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
        this is IOException -> "Tidak bisa terhubung ke Coding Portal. Cek koneksi internet."
        message?.contains("HTTP 401") == true -> "Coding Portal API key tidak valid atau tidak aktif."
        message?.contains("HTTP 429") == true -> "Limit Coding Portal sedang penuh. Coba lagi sebentar lagi."
        else -> "Perintah gagal diproses. Coba lagi."
    }

    private fun Throwable.scanUserMessage(): String = when {
        this is IOException -> "Tidak bisa terhubung ke Coding Portal. Cek koneksi internet."
        message?.contains("HTTP 401") == true -> "Coding Portal API key tidak valid atau tidak aktif."
        message?.contains("HTTP 429") == true -> "Limit Coding Portal sedang penuh. Coba lagi sebentar lagi."
        else -> "Struk gagal diproses. Coba foto yang lebih jelas."
    }

    private fun String.apiKeyHint(): String = "••••${takeLast(4)}"

    companion object {
        fun factory(
            repository: ShoppingListRepository,
            apiKeyStore: ApiKeyStore,
            nluEngine: NluEngine? = null,
            aiDebugStore: AiDebugStore = AiDebugStore(),
            themeStore: ThemeStore? = null,
            receiptRepository: ReceiptRepository? = null,
            receiptScanEngine: ReceiptScanEngine? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ShoppingListViewModel(
                    repository,
                    apiKeyStore,
                    nluEngine,
                    aiDebugStore,
                    themeStore,
                    receiptRepository,
                    receiptScanEngine,
                )
            }
        }
    }
}

private fun MapsCommand.feedbackMessage(): String = when (this) {
    is MapsCommand.Directions -> "Membuka rute ke $destination di Google Maps."
    is MapsCommand.Search -> buildString {
        append("Mencari \"$query\" di Google Maps.")
        if (askedOpenNow) append(" Filter \"Buka sekarang\" perlu di-tap di Maps.")
    }
}
