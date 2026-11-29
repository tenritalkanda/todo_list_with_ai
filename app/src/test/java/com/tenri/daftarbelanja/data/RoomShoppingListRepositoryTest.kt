package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomShoppingListRepositoryTest {
    @Test
    fun addItemTrimsAndNormalizesNameAndUnit() = runTest {
        val dao = FakeShoppingItemDao()
        val repository = RoomShoppingListRepository(dao, now = { 1_000L })

        val item = repository.addItem("  Jeruk Bali  ", 2.0, " KG ")

        assertEquals("Jeruk Bali", item.name)
        assertEquals("jeruk bali", item.normalizedName)
        assertEquals("kg", item.unit)
        assertEquals(1_000L, item.createdAt)
        assertEquals(1_000L, item.updatedAt)
    }

    @Test
    fun addItemRejectsBlankName() = runTest {
        val repository = RoomShoppingListRepository(FakeShoppingItemDao(), now = { 1_000L })

        val result = runCatching { repository.addItem("   ", null, null) }

        assertTrue(result.isFailure)
    }

    @Test
    fun addItemRejectsNonPositiveQuantity() = runTest {
        val repository = RoomShoppingListRepository(FakeShoppingItemDao(), now = { 1_000L })

        val result = runCatching { repository.addItem("Jeruk", 0.0, "kg") }

        assertTrue(result.isFailure)
    }

    @Test
    fun updateItemReturnsFalseWhenItemDoesNotExist() = runTest {
        val repository = RoomShoppingListRepository(FakeShoppingItemDao(), now = { 2_000L })
        val missing = ShoppingItemEntity(
            id = 99,
            name = "Jeruk",
            normalizedName = "jeruk",
            quantity = 1.0,
            unit = "kg",
            isBought = false,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

        assertFalse(repository.updateItem(missing))
    }

    @Test
    fun updateItemPreservesPhotoPath() = runTest {
        val repository = RoomShoppingListRepository(FakeShoppingItemDao(), now = { 1_000L })
        val item = repository.addItem("Coklat", 1.0, "pcs")

        assertTrue(repository.updateItem(item.copy(photoPath = "photo-abc.jpg")))

        assertEquals("photo-abc.jpg", repository.getItems().single().photoPath)
    }

    @Test
    fun observeItemsExposesDaoItems() = runTest {
        val dao = FakeShoppingItemDao()
        val repository = RoomShoppingListRepository(dao, now = { 1_000L })
        repository.addItem("Jeruk", 2.0, "kg")

        val items = repository.observeItems().first()

        assertEquals(1, items.size)
        assertEquals("Jeruk", items.first().name)
    }

    private class FakeShoppingItemDao : ShoppingItemDao {
        private val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
        private var nextId = 1L

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items

        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun insert(item: ShoppingItemEntity): Long {
            val id = nextId++
            items.value = items.value + item.copy(id = id)
            return id
        }

        override suspend fun update(item: ShoppingItemEntity): Int {
            val index = items.value.indexOfFirst { it.id == item.id }
            if (index == -1) return 0
            items.value = items.value.toMutableList().also { it[index] = item }
            return 1
        }

        override suspend fun deleteById(id: Long): Int {
            val before = items.value.size
            items.value = items.value.filterNot { it.id == id }
            return before - items.value.size
        }
    }
}
