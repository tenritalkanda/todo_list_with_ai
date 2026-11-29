package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.BackupItem
import com.tenri.daftarbelanja.data.BackupReceipt
import com.tenri.daftarbelanja.data.BackupReceiptItem
import com.tenri.daftarbelanja.data.BackupStore
import com.tenri.daftarbelanja.data.BackupTodoList
import com.tenri.daftarbelanja.data.BackupTodoTask
import com.tenri.daftarbelanja.data.FakePhotoStore
import com.tenri.daftarbelanja.data.ReceiptEntity
import com.tenri.daftarbelanja.data.ReceiptItemEntity
import com.tenri.daftarbelanja.data.ReceiptWithItems
import com.tenri.daftarbelanja.data.ShoppingBackup
import com.tenri.daftarbelanja.data.ShoppingBackupCodec
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.data.TodoListEntity
import com.tenri.daftarbelanja.data.TodoListWithTasks
import com.tenri.daftarbelanja.data.TodoTaskEntity
import com.tenri.daftarbelanja.data.ZipBackupCodec
import com.tenri.daftarbelanja.security.ApiKeyStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
    fun exportZipContainsItemsReceiptsTodosSettingsAndApiKey() = runTest(dispatcher) {
        val todoPhoto = FakePhotoStore()
        val store = sampleStore()
        val apiKeyStore = FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") }
        val themeStore = FakeThemeStore(ThemeMode.DARK)
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            themeStore = themeStore,
            backupStore = store,
            photoStore = todoPhoto,
        )

        val output = ByteArrayOutputStream()
        assertTrue(viewModel.exportBackupZip(output))

        val backup = ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray())).backup
        assertEquals(1, backup.items.size)
        assertEquals("Jeruk", backup.items.first().name)
        assertTrue(backup.items.first().isBought)
        assertEquals(1, backup.receipts.size)
        assertEquals("Indomaret", backup.receipts.first().storeName)
        assertEquals("ppe-sk-test-key-1234567890", backup.apiKey)
        assertEquals("dark", backup.themeMode)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("1 item"))
        assertFalse(viewModel.backupState.value.inProgress)
    }

    @Test
    fun exportZipEmbedsPhotoBytesForItemsAndTodos() = runTest(dispatcher) {
        val photoStore = FakePhotoStore()
        val itemPhoto = photoStore.save(byteArrayOf(1, 1, 1))
        val coverPhoto = photoStore.save(byteArrayOf(2, 2, 2))
        val taskPhoto = photoStore.save(byteArrayOf(3, 3, 3))
        val store = FakeBackupStore(
            items = listOf(
                ShoppingItemEntity(1, "Coklat", "coklat", null, null, false, 1L, 1L, itemPhoto),
            ),
            todoLists = listOf(
                TodoListWithTasks(
                    list = TodoListEntity(1, "Rumah Tangga", "rumah tangga", coverPhoto, 1L, 1L),
                    tasks = listOf(
                        TodoTaskEntity(1, 1, "Cuci piring", "cuci piring", taskPhoto, false, 1L, 1L),
                    ),
                ),
            ),
        )
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            backupStore = store,
            photoStore = photoStore,
        )

        val output = ByteArrayOutputStream()
        assertTrue(viewModel.exportBackupZip(output))

        val decoded = ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray()))
        assertEquals(3, decoded.photos.size)
        val manifestItemPhoto = decoded.backup.items.single().photoPath
        assertNotNull(manifestItemPhoto)
        assertArrayEquals(byteArrayOf(1, 1, 1), decoded.photos[manifestItemPhoto])
        val manifestList = decoded.backup.todoLists.single()
        assertArrayEquals(byteArrayOf(2, 2, 2), decoded.photos[manifestList.coverPhotoPath])
        assertArrayEquals(byteArrayOf(3, 3, 3), decoded.photos[manifestList.tasks.single().photoPath])
    }

    @Test
    fun restoreZipReplacesDataWritesPhotosAndAppliesSettings() = runTest(dispatcher) {
        val store = FakeBackupStore()
        val photoStore = FakePhotoStore()
        val apiKeyStore = FakeApiKeyStore()
        val themeStore = FakeThemeStore(ThemeMode.SYSTEM)
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            themeStore = themeStore,
            backupStore = store,
            photoStore = photoStore,
        )
        val backup = ShoppingBackup(
            exportedAt = 5_000L,
            apiKey = "ppe-sk-restored-key-0987654321",
            themeMode = "light",
            items = listOf(
                BackupItem("Sabun Mandi", 1.0, "pcs", false, 10L, 10L, "archive-item.jpg"),
            ),
            receipts = listOf(
                BackupReceipt(
                    storeName = "Alfamart",
                    createdAt = 20L,
                    items = listOf(BackupReceiptItem(name = "Roti", quantity = 1.0, totalPrice = 3_000L)),
                ),
            ),
            todoLists = listOf(
                BackupTodoList(
                    title = "Rumah Tangga",
                    coverPhotoPath = "archive-cover.jpg",
                    createdAt = 30L,
                    updatedAt = 30L,
                    tasks = listOf(
                        BackupTodoTask("Cuci piring", "archive-task.jpg", true, 31L, 31L),
                    ),
                ),
            ),
        )
        val zipOutput = ByteArrayOutputStream()
        ZipBackupCodec.encode(
            backup,
            mapOf(
                "archive-item.jpg" to byteArrayOf(1, 1),
                "archive-cover.jpg" to byteArrayOf(2, 2),
                "archive-task.jpg" to byteArrayOf(3, 3),
            ),
            zipOutput,
        )

        val success = viewModel.restoreBackup(ByteArrayInputStream(zipOutput.toByteArray()))

        assertTrue(success)
        assertEquals("Sabun Mandi", store.replacedItems?.single()?.name)
        val restoredItemPhoto = store.replacedItems?.single()?.photoPath
        assertNotNull(restoredItemPhoto)
        assertArrayEquals(byteArrayOf(1, 1), photoStore.read(restoredItemPhoto!!))
        val restoredList = store.replacedTodoLists?.single()
        assertEquals("Rumah Tangga", restoredList?.first?.title)
        assertArrayEquals(byteArrayOf(2, 2), photoStore.read(restoredList?.first?.coverPhotoPath!!))
        assertTrue(restoredList?.second?.single()?.isDone == true)
        assertArrayEquals(byteArrayOf(3, 3), photoStore.read(restoredList?.second?.single()?.photoPath!!))
        assertEquals(ThemeMode.LIGHT, themeStore.mode)
        assertEquals("ppe-sk-restored-key-0987654321", apiKeyStore.savedKey)
    }

    @Test
    fun restoreZipSweepsOrphanPhotosNotReferencedByBackup() = runTest(dispatcher) {
        val store = FakeBackupStore()
        val photoStore = FakePhotoStore()
        val orphan = photoStore.save(byteArrayOf(9, 9))
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            backupStore = store,
            photoStore = photoStore,
        )
        val zipOutput = ByteArrayOutputStream()
        ZipBackupCodec.encode(ShoppingBackup(exportedAt = 1L), emptyMap(), zipOutput)

        assertTrue(viewModel.restoreBackup(ByteArrayInputStream(zipOutput.toByteArray())))

        assertNull(photoStore.read(orphan))
    }

    @Test
    fun restoreMissingPhotoEntryRestoresEntityWithoutPhoto() = runTest(dispatcher) {
        val store = FakeBackupStore()
        val photoStore = FakePhotoStore()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            backupStore = store,
            photoStore = photoStore,
        )
        val zipOutput = ByteArrayOutputStream()
        ZipBackupCodec.encode(
            ShoppingBackup(
                exportedAt = 1L,
                items = listOf(BackupItem("Coklat", null, null, false, 1L, 1L, "hilang.jpg")),
            ),
            emptyMap(),
            zipOutput,
        )

        assertTrue(viewModel.restoreBackup(ByteArrayInputStream(zipOutput.toByteArray())))

        assertNull(store.replacedItems?.single()?.photoPath)
    }

    @Test
    fun restoreLegacyV1JsonStillWorks() = runTest(dispatcher) {
        val store = FakeBackupStore()
        val apiKeyStore = FakeApiKeyStore()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            apiKeyStore,
            backupStore = store,
        )
        val legacyJson = """
        {
            "schemaVersion": 1,
            "exportedAt": 1000,
            "apiKey": "ppe-sk-legacy-key-1234567890",
            "items": [
                {"name":"Jeruk","quantity":2.0,"unit":"kg","isBought":false,"createdAt":100,"updatedAt":100}
            ],
            "receipts": []
        }
        """.trimIndent()

        val success = viewModel.restoreBackup(ByteArrayInputStream(legacyJson.toByteArray()))

        assertTrue(success)
        assertEquals("Jeruk", store.replacedItems?.single()?.name)
        assertEquals("ppe-sk-legacy-key-1234567890", apiKeyStore.savedKey)
    }

    @Test
    fun restoreInvalidInputKeepsDataUntouchedAndShowsError() = runTest(dispatcher) {
        val store = sampleStore()
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
            backupStore = store,
        )

        val success = viewModel.restoreBackup(ByteArrayInputStream("bukan file backup".toByteArray()))

        assertFalse(success)
        assertNull(store.replacedItems)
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
        val zipOutput = ByteArrayOutputStream()
        ZipBackupCodec.encode(ShoppingBackup(exportedAt = 1L), emptyMap(), zipOutput)

        assertTrue(viewModel.restoreBackup(ByteArrayInputStream(zipOutput.toByteArray())))

        assertEquals("ppe-sk-existing-key-11112222", apiKeyStore.readKey())
    }

    @Test
    fun exportWithoutBackupStoreReportsAvailabilityError() = runTest(dispatcher) {
        val viewModel = ShoppingListViewModel(
            FakeShoppingListRepository(),
            FakeApiKeyStore(),
        )

        val success = viewModel.exportBackupZip(ByteArrayOutputStream())

        assertFalse(success)
        assertTrue(viewModel.backupState.value.message.orEmpty().contains("tidak tersedia", ignoreCase = true))
    }

    private class FakeBackupStore(
        private val items: List<ShoppingItemEntity> = emptyList(),
        private val receipts: List<ReceiptWithItems> = emptyList(),
        private val todoLists: List<TodoListWithTasks> = emptyList(),
    ) : BackupStore {
        var replacedItems: List<ShoppingItemEntity>? = null
        var replacedReceipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>? = null
        var replacedTodoLists: List<Pair<TodoListEntity, List<TodoTaskEntity>>>? = null

        override suspend fun loadItems(): List<ShoppingItemEntity> = items

        override suspend fun loadReceipts(): List<ReceiptWithItems> = receipts

        override suspend fun loadTodoLists(): List<TodoListWithTasks> = todoLists

        override suspend fun replaceAll(
            items: List<ShoppingItemEntity>,
            receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
            todoLists: List<Pair<TodoListEntity, List<TodoTaskEntity>>>,
        ) {
            replacedItems = items
            replacedReceipts = receipts
            replacedTodoLists = todoLists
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
            ShoppingItemEntity(1, name, name, quantity, unit, false, 1L, 1L)

        override suspend fun updateItem(item: ShoppingItemEntity): Boolean = true

        override suspend fun deleteItem(id: Long): Boolean = true
    }
}
