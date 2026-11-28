package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.nlu.AiDebugStore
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
