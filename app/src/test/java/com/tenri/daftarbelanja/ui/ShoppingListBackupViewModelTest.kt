package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.BackupItem
import com.tenri.daftarbelanja.data.BackupReceipt
import com.tenri.daftarbelanja.data.BackupReceiptItem
import com.tenri.daftarbelanja.data.BackupStore
import com.tenri.daftarbelanja.data.ReceiptEntity
import com.tenri.daftarbelanja.data.ReceiptItemEntity
import com.tenri.daftarbelanja.data.ReceiptWithItems
import com.tenri.daftarbelanja.data.ShoppingBackup
import com.tenri.daftarbelanja.data.ShoppingBackupCodec
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.security.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListBackupViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleStore() = FakeBackupStore(
        items = listOf(
            ShoppingItemEntity(
                id = 1,
                name = "Jeruk",
                normalizedName = "jeruk",
                quantity = 2.0,
                unit = "kg",
                isBought = true,
                createdAt = 1_000L,
                updatedAt = 2_000L,
            ),
        ),
        receipts = listOf(
            ReceiptWithItems(
                receipt = ReceiptEntity(
                    id = 7,
                    storeName = "Indomaret",
                    receiptDate = "2026-11-29",
                    totalItems = 1,
                    totalDiscount = 0L,
                    totalShopping = 5_000L,
                    cash = 10_000L,
                    change = 5_000L,
                    createdAt = 3_000L,
                ),
                items = listOf(
                    ReceiptItemEntity(
                        id = 9,
                        receiptId = 7,
                        name = "Air Mineral",
                        quantity = 1.0,
                        unit = "botol",
                        unitPrice = 5_000L,
                        totalPrice = 5_000L,
                    ),
                ),
            ),
        ),
    )

    @Test
    fun exportBackupJsonContainsItemsReceiptsSettingsAndApiKey() = runTest(dispatcher) {
        val store = sampleStore()
        val apiKeyStore = FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") }
        val themeStore = FakeThemeStore(ThemeMode.DARK)
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            themeStore = themeStore,
            backupStore = store,
        )

        val json = viewModel.exportBackupJson()

        val backup = ShoppingBackupCodec.decode(requireNotNull(json))
        assertEquals(1, backup.items.size)
        assertEquals("Jeruk", backup.items.first().name)
        assertEquals(2.0, backup.items.first().quantity)
        assertEquals("kg", backup.items.first().unit)
        assertTrue(backup.items.first().isBought)
        assertEquals(1, backup.receipts.size)
        assertEquals("Indomaret", backup.receipts.first().storeName)
        assertEquals("Air Mineral", backup.receipts.first().items.first().name)
        assertEquals("ppe-sk-test-key-1234567890", backup.apiKey)
        assertEquals("dark", backup.themeMode)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("1 item"))
        assertFalse(viewModel.backupState.value.inProgress)
    }

    @Test
    fun restoreBackupReplacesStoreDataAndAppliesSettings() = runTest(dispatcher) {
        val store = FakeBackupStore()
        val apiKeyStore = FakeApiKeyStore()
        val themeStore = FakeThemeStore(ThemeMode.SYSTEM)
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            themeStore = themeStore,
            backupStore = store,
        )
        val json = ShoppingBackupCodec.encode(
            ShoppingBackup(
                exportedAt = 5_000L,
                apiKey = "ppe-sk-restored-key-0987654321",
                themeMode = "light",
                items = listOf(
                    BackupItem(
                        name = "Sabun Mandi",
                        quantity = 1.0,
                        unit = "pcs",
                        isBought = false,
                        createdAt = 10L,
                        updatedAt = 10L,
                    ),
                ),
                receipts = listOf(
                    BackupReceipt(
                        storeName = "Alfamart",
                        createdAt = 20L,
                        items = listOf(
                            BackupReceiptItem(name = "Roti", quantity = 1.0, totalPrice = 3_000L),
                        ),
                    ),
                ),
            ),
        )

        val success = viewModel.restoreBackupJson(json)

        assertTrue(success)
        assertEquals(1, store.replacedItems?.size)
        assertEquals("Sabun Mandi", store.replacedItems?.first()?.name)
        assertEquals("sabun mandi", store.replacedItems?.first()?.normalizedName)
        assertEquals(0L, store.replacedItems?.first()?.id)
        assertEquals(1, store.replacedReceipts?.size)
        assertEquals("Alfamart", store.replacedReceipts?.first()?.first?.storeName)
        assertEquals(ThemeMode.LIGHT, themeStore.mode)
        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)
        assertEquals("ppe-sk-restored-key-0987654321", apiKeyStore.savedKey)
        assertTrue(viewModel.apiKeyConfigured.value)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("Restore selesai"))
    }

    @Test
    fun restoreInvalidJsonKeepsDataUntouchedAndShowsError() = runTest(dispatcher) {
        val store = sampleStore()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            backupStore = store,
        )

        val success = viewModel.restoreBackupJson("bukan file backup")

        assertFalse(success)
        assertNull(store.replacedItems)
        assertNull(store.replacedReceipts)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("backup", ignoreCase = true))
    }

    @Test
    fun restoreWithoutApiKeyKeepsExistingKey() = runTest(dispatcher) {
        val apiKeyStore = FakeApiKeyStore().apply { saveKey("ppe-sk-existing-key-11112222") }
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            backupStore = FakeBackupStore(),
        )
        val json = ShoppingBackupCodec.encode(
            ShoppingBackup(exportedAt = 1L, apiKey = null, themeMode = null),
        )

        assertTrue(viewModel.restoreBackupJson(json))
        assertEquals("ppe-sk-existing-key-11112222", apiKeyStore.readKey())
    }

    @Test
    fun exportWithoutBackupStoreReportsAvailabilityError() = runTest(dispatcher) {
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
        )

        val json = viewModel.exportBackupJson()

        assertNull(json)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("tidak tersedia", ignoreCase = true))
    }

    private class FakeBackupStore(
        private val items: List<ShoppingItemEntity> = emptyList(),
        private val receipts: List<ReceiptWithItems> = emptyList(),
    ) : BackupStore {
        var replacedItems: List<ShoppingItemEntity>? = null
        var replacedReceipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>? = null

        override suspend fun loadItems(): List<ShoppingItemEntity> = items

        override suspend fun loadReceipts(): List<ReceiptWithItems> = receipts

        override suspend fun replaceAll(
            items: List<ShoppingItemEntity>,
            receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
        ) {
            replacedItems = items
            replacedReceipts = receipts
        }
    }

    private class FakeThemeStore(var mode: ThemeMode = ThemeMode.SYSTEM) : ThemeStore {
        override fun read(): ThemeMode = mode

        override fun write(mode: ThemeMode) {
            this.mode = mode
        }
    }

    private class FakeApiKeyStore : ApiKeyStore {
        var savedKey: String? = null

        override fun readKey(): String? = savedKey

        override fun saveKey(key: String) {
            savedKey = key
        }

        override fun clear() {
            savedKey = null
        }
    }

    private class FakeShoppingListRepository : ShoppingListRepository {
        private val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items

        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity =
            error("tidak dipakai di tes backup")

        override suspend fun updateItem(item: ShoppingItemEntity): Boolean = false

        override suspend fun deleteItem(id: Long): Boolean = false
    }
}