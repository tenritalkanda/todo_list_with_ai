package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.nlu.ItemSpec
import com.tenri.daftarbelanja.nlu.NluEngine
import com.tenri.daftarbelanja.nlu.NluInference
import com.tenri.daftarbelanja.nlu.ParsedNlu
import com.tenri.daftarbelanja.nlu.ShoppingAction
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListCommandViewModelTest {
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
    fun textCommandAddsItemAndShowsConfirmation() = runTest(dispatcher) {
        val repository = FakeRepository()
        val viewModel = ShoppingListViewModel(
            repository = repository,
            apiKeyStore = FakeKeyStore(),
            nluEngine = FakeNluEngine(
                ParsedNlu.Actions(listOf(ShoppingAction.Add(listOf(ItemSpec("jeruk", 2.0, "kg"))))),
            ),
        )

        viewModel.processTextCommand("tambah jeruk 2 kg")
        advanceUntilIdle()

        assertEquals("jeruk", repository.items.value.single().name)
        assertEquals("Jeruk ditambahkan.", viewModel.commandState.value.message)
        assertFalse(viewModel.commandState.value.isClarification)
    }

    @Test
    fun clarificationCommandDoesNotMutateRepository() = runTest(dispatcher) {
        val repository = FakeRepository()
        val viewModel = ShoppingListViewModel(
            repository = repository,
            apiKeyStore = FakeKeyStore(),
            nluEngine = FakeNluEngine(ParsedNlu.Clarification("Barang mana yang dimaksud?")),
        )

        viewModel.processTextCommand("ubah jeruk")
        advanceUntilIdle()

        assertTrue(repository.items.value.isEmpty())
        assertEquals("Barang mana yang dimaksud?", viewModel.commandState.value.message)
        assertTrue(viewModel.commandState.value.isClarification)
    }

    @Test
    fun voiceCommandKeepsSttLatencyInCommandState() = runTest(dispatcher) {
        val repository = FakeRepository()
        val viewModel = ShoppingListViewModel(
            repository = repository,
            apiKeyStore = FakeKeyStore(),
            nluEngine = FakeNluEngine(
                ParsedNlu.Actions(listOf(ShoppingAction.Add(listOf(ItemSpec("jeruk", 2.0, "kg"))))),
            ),
        )

        viewModel.processTextCommand("tambah jeruk 2 kg", sttLatencyMs = 120, sttEngine = "Android")
        advanceUntilIdle()

        assertEquals(120L, viewModel.commandState.value.sttLatencyMs)
        assertEquals("Android", viewModel.commandState.value.sttEngine)
    }


    @Test
    fun commandWithoutCodingPortalKeyShowsProviderMessage() = runTest(dispatcher) {
        val viewModel = ShoppingListViewModel(
            repository = FakeRepository(),
            apiKeyStore = FakeKeyStore(storedKey = null),
            nluEngine = FakeNluEngine(ParsedNlu.Unknown),
        )

        viewModel.processTextCommand("tambah jeruk 2 kg")
        advanceUntilIdle()

        assertEquals("Coding Portal API key belum diatur.", viewModel.commandState.value.message)
        assertTrue(viewModel.commandState.value.isClarification)
    }

    @Test
    fun commandSendsAllItemsToNluIncludingBoughtOnes() = runTest(dispatcher) {
        val repository = FakeRepository().apply {
            seed(
                item(id = 1, name = "jeruk", isBought = false),
                item(id = 2, name = "susu", isBought = true),
            )
        }
        val engine = RecordingNluEngine(ParsedNlu.Actions(listOf(ShoppingAction.Read)))
        val viewModel = ShoppingListViewModel(
            repository = repository,
            apiKeyStore = FakeKeyStore(),
            nluEngine = engine,
        )

        viewModel.processTextCommand("susu balikin lagi, belum dibeli ternyata")
        advanceUntilIdle()

        assertEquals(listOf("jeruk", "susu (sudah dibeli)"), engine.lastItemNames)
    }

    private class RecordingNluEngine(private val result: ParsedNlu) : NluEngine {
        var lastItemNames: List<String>? = null
            private set

        override suspend fun parseCommand(
            transcript: String,
            itemNames: List<String>,
            lastAffectedName: String?,
        ): NluInference {
            lastItemNames = itemNames
            return NluInference(result, 10)
        }
    }

    private fun item(id: Long, name: String, isBought: Boolean = false) = ShoppingItemEntity(
        id = id,
        name = name,
        normalizedName = name,
        quantity = null,
        unit = null,
        isBought = isBought,
        createdAt = id,
        updatedAt = id,
    )

    private class FakeNluEngine(private val result: ParsedNlu) : NluEngine {
        override suspend fun parseCommand(
            transcript: String,
            itemNames: List<String>,
            lastAffectedName: String?,
        ): NluInference = NluInference(result, 10)
    }

    private class FakeKeyStore(private val storedKey: String? = "ppe-sk-test-key-1234567890") : ApiKeyStore {
        override fun readKey(): String? = storedKey
        override fun saveKey(key: String) = Unit
        override fun clear() = Unit
    }

    private class FakeRepository : ShoppingListRepository {
        val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
        private var nextId = 1L

        fun seed(vararg seededItems: ShoppingItemEntity) {
            items.value = seededItems.toList()
        }

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items
        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity {
            val item = ShoppingItemEntity(nextId++, name, name, quantity, unit, false, 0, 0)
            items.value += item
            return item
        }

        override suspend fun updateItem(item: ShoppingItemEntity): Boolean = true
        override suspend fun deleteItem(id: Long): Boolean = true
    }
}
