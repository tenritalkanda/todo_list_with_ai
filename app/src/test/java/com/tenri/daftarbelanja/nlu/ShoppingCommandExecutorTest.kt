package com.tenri.daftarbelanja.nlu

import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingCommandExecutorTest {
    @Test
    fun addMultipleItemsAddsAllItems() = runTest {
        val repository = FakeRepository()
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(
                ShoppingAction.Add(
                    listOf(
                        ItemSpec("beras", 5.0, "kg"),
                        ItemSpec("telur", 1.0, "rak"),
                    ),
                ),
            ),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(2, repository.items.value.size)
        assertEquals("2 barang ditambahkan.", (result as CommandResult.Success).message)
    }

    @Test
    fun updateExistingItemChangesQuantityAndUnit() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg")) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Update(targetName = "jeruk", quantity = 3.0, unit = "kg")),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(3.0, repository.items.value.single().quantity)
        assertEquals("Jeruk diubah.", (result as CommandResult.Success).message)
    }

    @Test
    fun ambiguousUpdateDoesNotMutateItems() = runTest {
        val repository = FakeRepository().apply {
            seed(item(1, "jeruk bali", 2.0, "kg"), item(2, "jeruk sunkis", 1.0, "kg"))
        }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Update(targetName = "jeruk", quantity = 3.0)),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Clarification)
        assertEquals(2.0, repository.items.value[0].quantity)
        assertEquals(1.0, repository.items.value[1].quantity)
    }

    @Test
    fun updateWithoutTargetUsesLastAffectedItem() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg")) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Update(targetName = null, quantity = 3.0, unit = "kg")),
            lastAffectedName = "jeruk",
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(3.0, repository.items.value.single().quantity)
    }

    @Test
    fun deleteExistingItemRemovesIt() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "susu", 1.0, "liter")) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Delete(targetName = "susu")),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertTrue(repository.items.value.isEmpty())
    }

    @Test
    fun deleteAllMatchesRemovesEveryDuplicate() = runTest {
        val repository = FakeRepository().apply {
            seed(
                item(1, "jeruk", 2.0, "kg"),
                item(2, "jeruk", null, null),
                item(3, "susu", 1.0, "liter"),
            )
        }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Delete(targetName = "jeruk", allMatches = true)),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(listOf("susu"), repository.items.value.map { it.name })
        assertEquals("2 barang dihapus: Jeruk.", (result as CommandResult.Success).message)
    }

    @Test
    fun searchReportsPendingAndBoughtMatches() = runTest {
        val repository = FakeRepository().apply {
            seed(
                item(1, "jeruk", 2.0, "kg"),
                item(2, "jeruk", null, null, isBought = true),
                item(3, "susu", 1.0, "liter"),
            )
        }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(listOf(ShoppingAction.Search("jeruk")), lastAffectedName = null)

        assertTrue(result is CommandResult.Success)
        assertEquals(
            "Ada 2 barang cocok: Jeruk 2 kg belum dibeli; Jeruk sudah dibeli.",
            (result as CommandResult.Success).message,
        )
    }

    @Test
    fun searchMissingItemSaysNotInList() = runTest {
        val repository = FakeRepository()
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(listOf(ShoppingAction.Search("jeruk")), lastAffectedName = null)

        assertEquals("jeruk tidak ada di daftar belanja.", (result as CommandResult.Success).message)
    }

    @Test
    fun readReturnsCurrentListSummary() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg")) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(listOf(ShoppingAction.Read), lastAffectedName = null)

        assertTrue(result is CommandResult.Success)
        assertEquals("Daftar belanja: Jeruk 2 kg.", (result as CommandResult.Success).message)
    }

    @Test
    fun addItemMatchingBoughtItemRevivesItInsteadOfDuplicating() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg", isBought = true)) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Add(listOf(ItemSpec("jeruk", 1.0, null)))),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(1, repository.items.value.size)
        val revived = repository.items.value.single()
        assertFalse(revived.isBought)
        assertEquals(1.0, revived.quantity)
        assertEquals("Jeruk dikembalikan ke belum dibeli.", (result as CommandResult.Success).message)
    }

    @Test
    fun updateIsBoughtFalseFindsBoughtItem() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg", isBought = true)) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Update(targetName = "jeruk", isBought = false)),
            lastAffectedName = null,
        )

        assertTrue(result is CommandResult.Success)
        assertFalse(repository.items.value.single().isBought)
        assertEquals("Jeruk dikembalikan ke belum dibeli.", (result as CommandResult.Success).message)
    }

    @Test
    fun updateWithoutTargetUsesLastAffectedBoughtItem() = runTest {
        val repository = FakeRepository().apply { seed(item(1, "jeruk", 2.0, "kg", isBought = true)) }
        val executor = ShoppingCommandExecutor(repository)

        val result = executor.execute(
            listOf(ShoppingAction.Update(targetName = null, isBought = false)),
            lastAffectedName = "jeruk",
        )

        assertTrue(result is CommandResult.Success)
        assertFalse(repository.items.value.single().isBought)
    }

    private fun item(
        id: Long,
        name: String,
        quantity: Double?,
        unit: String?,
        isBought: Boolean = false,
    ) = ShoppingItemEntity(
        id = id,
        name = name,
        normalizedName = name,
        quantity = quantity,
        unit = unit,
        isBought = isBought,
        createdAt = id,
        updatedAt = id,
    )

    private class FakeRepository : ShoppingListRepository {
        val items = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
        private var nextId = 100L

        fun seed(vararg seededItems: ShoppingItemEntity) {
            items.value = seededItems.toList()
        }

        override fun observeItems(): Flow<List<ShoppingItemEntity>> = items

        override suspend fun getItems(): List<ShoppingItemEntity> = items.value

        override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity {
            val created = ShoppingItemEntity(nextId++, name, name, quantity, unit, false, 0, 0)
            items.value += created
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
}
