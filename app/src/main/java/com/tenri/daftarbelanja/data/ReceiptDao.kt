package com.tenri.daftarbelanja.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ReceiptDao {
    @Insert
    abstract suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert
    abstract suspend fun insertReceiptItems(items: List<ReceiptItemEntity>)

    @Transaction
    open suspend fun insertReceiptWithItems(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>,
    ): ReceiptEntity {
        val receiptId = insertReceipt(receipt)
        insertReceiptItems(items.map { it.copy(receiptId = receiptId) })
        return receipt.copy(id = receiptId)
    }

    @Transaction
    @Query("SELECT * FROM receipts ORDER BY createdAt DESC")
    abstract fun observeReceiptsWithItems(): Flow<List<ReceiptWithItems>>
}
