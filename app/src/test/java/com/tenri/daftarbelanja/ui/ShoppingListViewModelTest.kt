package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.ReceiptEntity
import com.tenri.daftarbelanja.data.ReceiptItemEntity
import com.tenri.daftarbelanja.data.ReceiptRepository
import com.tenri.daftarbelanja.data.ReceiptWithItems
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.nlu.AiDebugStore
import com.tenri.daftarbelanja.nlu.ReceiptScanEngine
import com.tenri.daftarbelanja.nlu.ReceiptScanInference
import com.tenri.daftarbelanja.nlu.ReceiptScanItem
import com.tenri.daftarbelanja.nlu.ReceiptScanResult
import com.tenri.daftarbelanja.security.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun setBoughtUpdatesItemInRepository() = runTest(dispatcher) {
        val repository = FakeShoppingListRepository()
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore())
        val item = ShoppingItemEntity(
            id = 1,
            name = "Jeruk",
            normalizedName = "jeruk",
            quantity = 2.0,
            unit = "kg",
            isBought = false,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

        viewModel.setBought(item, true)
        advanceUntilIdle()

        assertTrue(repository.updatedItems.single().isBought)
    }

    @Test
    fun saveApiKeyStoresNormalizedKeyAndUpdatesState() {
        val store = FakeApiKeyStore()
        val viewModel = ShoppingListViewModel(FakeShoppingListRepository(), store)
        val key = "ppe-sk-test-key-1234567890"

        val result = viewModel.saveApiKey("  $key  ")

        assertTrue(result)
        assertEquals(key, store.savedKey)
        assertTrue(viewModel.apiKeyConfigured.value)
        assertEquals("••••7890", viewModel.apiKeyHint.value)
        assertNull(viewModel.apiKeyError.value)
    }

    @Test
    fun saveApiKeyRejectsInvalidKeyWithoutStoring() {
        val store = FakeApiKeyStore()
        val viewModel = ShoppingListViewModel(FakeShoppingListRepository(), store)

        val result = viewModel.saveApiKey("sk-short")

        assertFalse(result)
        assertNull(store.savedKey)
        assertFalse(viewModel.apiKeyConfigured.value)
        assertEquals("API key terlalu pendek atau tidak valid.", viewModel.apiKeyError.value)
    }

    @Test
    fun clearApiKeyRemovesStoredKeyAndState() {
        val store = FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") }
        val viewModel = ShoppingListViewModel(FakeShoppingListRepository(), store)

        viewModel.clearApiKey()

        assertNull(store.readKey())
        assertFalse(viewModel.apiKeyConfigured.value)
        assertNull(viewModel.apiKeyHint.value)
    }

    @Test
    fun exposesLatestAiDebugExchange() {
        val debugStore = AiDebugStore()
        debugStore.recordRequest("""{"model":"deepseek-v4.1-flash"}""")
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            aiDebugStore = debugStore,
        )

        assertEquals("""{"model":"deepseek-v4.1-flash"}""", viewModel.aiDebugExchange.value?.requestJson)
    }

    @Test
    fun uiStateSortsItemsAlphabeticallyWithinEachSection() = runTest(dispatcher) {
        val repository = FakeShoppingListRepository().apply {
            seed(
                item(1, "mie goreng", isBought = false),
                item(2, "teh botol", isBought = true),
                item(3, "jeruk", isBought = false),
                item(4, "permen Haw Flex", isBought = false),
                item(5, "apel", isBought = true),
            )
        }
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore())

        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(
            listOf("jeruk", "mie goreng", "permen Haw Flex", "apel", "teh botol"),
            viewModel.uiState.value.items.map { it.name },
        )
    }

    @Test
    fun themeModeStartsFromStoreAndPersistsChanges() {
        val themeStore = FakeThemeStore(ThemeMode.LIGHT)
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            themeStore = themeStore,
        )

        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)

        viewModel.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, viewModel.themeMode.value)
        assertEquals(ThemeMode.DARK, themeStore.saved)
    }


    @Test
    fun scanReceiptAutoSavesReceiptHistory() = runTest(dispatcher) {
        val scan = ReceiptScanResult(
            store = "Alfamart",
            date = "10-01-2026",
            items = listOf(
                ReceiptScanItem("CHITATO SP P65G", 1.0, null, 12900, 12900),
                ReceiptScanItem("ULTRA M FCT125ML", 2.0, null, 4500, 9000),
            ),
            totalItems = 2,
            totalDiscount = 800,
            totalShopping = 21900,
            cash = 25000,
            change = 3100,
        )
        val scanEngine = FakeReceiptScanEngine(ReceiptScanInference(scan, totalTokens = 321))
        val receiptRepository = FakeReceiptRepository()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") },
            receiptRepository = receiptRepository,
            receiptScanEngine = scanEngine,
        )

        viewModel.scanReceipt(byteArrayOf(1, 2, 3), mimeType = "image/jpeg")
        advanceUntilIdle()

        assertEquals(1, scanEngine.receivedImages.size)
        assertEquals("image/jpeg", scanEngine.receivedMimeTypes.single())
        val (receipt, items) = receiptRepository.saved.single()
        assertEquals("Alfamart", receipt.storeName)
        assertEquals("10-01-2026", receipt.receiptDate)
        assertEquals(2, receipt.totalItems)
        assertEquals(800L, receipt.totalDiscount)
        assertEquals(21900L, receipt.totalShopping)
        assertEquals(2, items.size)
        assertEquals("ULTRA M FCT125ML", items[1].name)
        assertEquals(4500L, items[1].unitPrice)
        assertFalse(viewModel.commandState.value.isProcessing)
        assertEquals(321, viewModel.commandState.value.totalTokens)
        assertTrue(viewModel.commandState.value.message!!.contains("2 item"))
        assertTrue(viewModel.commandState.value.message!!.contains("Alfamart"))
    }

    @Test
    fun scanReceiptFailureDoesNotSavePartialHistory() = runTest(dispatcher) {
        val scanEngine = FakeReceiptScanEngine(error = IllegalStateException("parse failed"))
        val receiptRepository = FakeReceiptRepository()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") },
            receiptRepository = receiptRepository,
            receiptScanEngine = scanEngine,
        )

        viewModel.scanReceipt(byteArrayOf(1), mimeType = "image/jpeg")
        advanceUntilIdle()

        assertTrue(receiptRepository.saved.isEmpty())
        assertFalse(viewModel.commandState.value.isProcessing)
        assertEquals("Struk gagal diproses. Coba foto yang lebih jelas.", viewModel.commandState.value.message)
    }

    @Test
    fun exposesReceiptHistory() = runTest(dispatcher) {
        val receiptRepository = FakeReceiptRepository()
        receiptRepository.seed(
            ReceiptWithItems(
                receipt = ReceiptEntity(
                    id = 1,
                    storeName = "Alfamart",
                    receiptDate = "10-01-2026",
                    totalItems = 1,
                    totalDiscount = 0,
                    totalShopping = 12900,
                    cash = 15000,
                    change = 2100,
                    createdAt = 123,
                ),
                items = listOf(
                    ReceiptItemEntity(
                        id = 1,
                        receiptId = 1,
                        name = "CHITATO SP P65G",
                        quantity = 1.0,
                        unit = null,
                        unitPrice = 12900,
                        totalPrice = 12900,
                    ),
                ),
            ),
        )
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            receiptRepository = receiptRepository,
        )

        backgroundScope.launch { viewModel.receiptHistory.collect {} }
        advanceUntilIdle()

        assertEquals("Alfamart", viewModel.receiptHistory.value.single().receipt.storeName)
        assertEquals("CHITATO SP P65G", viewModel.receiptHistory.value.single().items.single().name)
    }

    private class FakeThemeStore(initial: ThemeMode = ThemeMode.SYSTEM) : ThemeStore {
        var saved: ThemeMode? = null
            private set
        private var current = initial

        override fun read(): ThemeMode = current

        override fun write(mode: ThemeMode) {
            current = mode
            saved = mode
        }
    }

    private fun item(id: Long, name: String, isBought: Boolean) = ShoppingItemEntity(
        id = id,
        name = name,
        normalizedName = name.lowercase(),
        quantity = null,
        unit = null,
        isBought = isBought,
        createdAt = id,
        updatedAt = id,
    )

    private class FakeShoppingListRepository : ShoppingListRepository {
        private val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
        val updatedItems = mutableListOf<ShoppingItemEntity>()

        fun seed(vararg seededItems: ShoppingItemEntity) {
            items.value = seededItems.toList()
        }

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items

        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity {
            error("Not used")
        }

        override suspend fun updateItem(item: ShoppingItemEntity): Boolean {
            updatedItems += item
            return true
        }

        override suspend fun deleteItem(id: Long): Boolean = true
    }


    private class FakeReceiptScanEngine(
        private val inference: ReceiptScanInference? = null,
        private val error: Throwable? = null,
    ) : ReceiptScanEngine {
        val receivedImages = mutableListOf<ByteArray>()
        val receivedMimeTypes = mutableListOf<String>()

        override suspend fun scanReceipt(imageBytes: ByteArray, mimeType: String): ReceiptScanInference {
            receivedImages += imageBytes
            receivedMimeTypes += mimeType
            error?.let { throw it }
            return inference ?: error("Not used")
        }
    }

    private class FakeReceiptRepository : ReceiptRepository {
        private val receipts = MutableStateFlow<List<ReceiptWithItems>>(emptyList())
        val saved = mutableListOf<Pair<ReceiptEntity, List<ReceiptItemEntity>>>()

        fun seed(vararg receiptWithItems: ReceiptWithItems) {
            receipts.value = receiptWithItems.toList()
        }

        override fun observeReceiptsWithItems(): Flow<List<ReceiptWithItems>> = receipts

        override suspend fun saveReceipt(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): ReceiptEntity {
            saved += receipt to items
            return receipt.copy(id = 1)
        }
    }

    private class FakeApiKeyStore : ApiKeyStore {
        var savedKey: String? = null
            private set

        override fun readKey(): String? = savedKey

        override fun saveKey(key: String) {
            savedKey = key
        }

        override fun clear() {
            savedKey = null
        }
    }
}
