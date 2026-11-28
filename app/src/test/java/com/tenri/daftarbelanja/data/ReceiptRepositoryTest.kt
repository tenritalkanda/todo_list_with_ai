package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptRepositoryTest {
    @Test
    fun saveReceiptAssignsReceiptIdToItemsAndAppliesTimestamp() = runTest {
        val dao = FakeReceiptDao()
        val repository = RoomReceiptRepository(dao, now = { 123L })
        val receipt = ReceiptEntity(
            storeName = "Alfamart",
            receiptDate = "10-01-2026",
            totalItems = 1,
            totalDiscount = 800,
            totalShopping = 51900,
            cash = 55000,
            change = 3100,
            createdAt = 0,
        )
        val items = listOf(
            ReceiptItemEntity(
                receiptId = 0,
                name = "CHITATO SP P65G",
                quantity = 1.0,
                unit = null,
                unitPrice = 12900,
                totalPrice = 12900,
            ),
        )

        val saved = repository.saveReceipt(receipt, items)

        assertEquals(1L, saved.id)
        assertEquals(123L, saved.createdAt)
        assertEquals(listOf(1L), dao.insertedItems.map { it.receiptId })
    }

    @Test
    fun saveReceiptRejectsEmptyItemsBeforeWriting() = runTest {
        val dao = FakeReceiptDao()
        val repository = RoomReceiptRepository(dao)
        val receipt = ReceiptEntity(
            storeName = null,
            receiptDate = null,
            totalItems = null,
            totalDiscount = null,
            totalShopping = null,
            cash = null,
            change = null,
            createdAt = 0,
        )

        val result = runCatching { repository.saveReceipt(receipt, emptyList()) }

        assertTrue(result.isFailure)
        assertFalse(dao.insertReceiptCalled)
    }

    private class FakeReceiptDao : ReceiptDao() {
        val insertedItems = mutableListOf<ReceiptItemEntity>()
        var insertReceiptCalled = false
            private set

        override suspend fun insertReceipt(receipt: ReceiptEntity): Long {
            insertReceiptCalled = true
            return 1L
        }

        override suspend fun insertReceiptItems(items: List<ReceiptItemEntity>) {
            insertedItems += items
        }

        override fun observeReceiptsWithItems(): Flow<List<ReceiptWithItems>> = MutableStateFlow(emptyList())
    }
}
