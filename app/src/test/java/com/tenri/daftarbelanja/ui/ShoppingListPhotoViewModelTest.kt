package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.FakePhotoStore
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingListPhotoViewModelTest {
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
    fun attachItemPhotoSavesBytesAndSetsPhotoPath() = runTest(dispatcher) {
        val repository = FakeRepository().apply { seed(item(1, "coklat")) }
        val photoStore = FakePhotoStore()
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val target = repository.items.value.single()

        viewModel.attachItemPhoto(target, byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val updated = repository.items.value.single()
        assertNotNull(updated.photoPath)
        assertEquals(listOf(1.toByte(), 2.toByte(), 3.toByte()), photoStore.read(updated.photoPath!!)!!.toList())
    }

    @Test
    fun attachItemPhotoReplacingDeletesOldFile() = runTest(dispatcher) {
        val photoStore = FakePhotoStore()
        val oldPhoto = photoStore.save(byteArrayOf(9))
        val repository = FakeRepository().apply { seed(item(1, "coklat").copy(photoPath = oldPhoto)) }
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val target = repository.items.value.single()

        viewModel.attachItemPhoto(target, byteArrayOf(2))
        advanceUntilIdle()

        assertNull(photoStore.read(oldPhoto))
        assertEquals(listOf(2.toByte()), photoStore.read(repository.items.value.single().photoPath!!)!!.toList())
    }

    @Test
    fun removeItemPhotoClearsPathAndDeletesFile() = runTest(dispatcher) {
        val photoStore = FakePhotoStore()
        val photo = photoStore.save(byteArrayOf(9))
        val repository = FakeRepository().apply { seed(item(1, "coklat").copy(photoPath = photo)) }
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val target = repository.items.value.single()

        viewModel.removeItemPhoto(target)
        advanceUntilIdle()

        assertNull(repository.items.value.single().photoPath)
        assertNull(photoStore.read(photo))
    }

    @Test
    fun deleteItemDeletesItsPhotoFile() = runTest(dispatcher) {
        val photoStore = FakePhotoStore()
        val photo = photoStore.save(byteArrayOf(9))
        val repository = FakeRepository().apply { seed(item(1, "coklat").copy(photoPath = photo)) }
        val viewModel = ShoppingListViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val target = repository.items.value.single()

        viewModel.deleteItem(target)
        advanceUntilIdle()

        assertNull(photoStore.read(photo))
    }

    private fun item(id: Long, name: String) = ShoppingItemEntity(
        id = id,
        name = name,
        normalizedName = name,
        quantity = null,
        unit = null,
        isBought = false,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private class FakeRepository : ShoppingListRepository {
        val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())

        fun seed(vararg newItems: ShoppingItemEntity) {
            items.value = newItems.toList()
        }

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items

        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity {
            val created = ShoppingItemEntity(
                id = (items.value.maxOfOrNull { it.id } ?: 0) + 1,
                name = name,
                normalizedName = name,
                quantity = quantity,
                unit = unit,
                isBought = false,
                createdAt = 1L,
                updatedAt = 1L,
            )
            items.value = items.value + created
            return created
        }

        override suspend fun updateItem(item: ShoppingItemEntity): Boolean {
            val index = items.value.indexOfFirst { it.id == item.id }
            if (index == -1) return false
            items.value = items.value.toMutableList().also { it[index] = item }
            return true
        }

        override suspend fun deleteItem(id: Long): Boolean {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return before != items.value.size
        }
    }

    private class FakeApiKeyStore : ApiKeyStore {
        override fun readKey(): String? = null
        override fun saveKey(key: String) {}
        override fun clear() {}
    }
}
