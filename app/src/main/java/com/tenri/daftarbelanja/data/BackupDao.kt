package com.tenri.daftarbelanja.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction

@Dao
abstract class BackupDao {
    @Query("SELECT * FROM shopping_items ORDER BY createdAt ASC")
    abstract suspend fun getAllItems(): List<ShoppingItemEntity>

    @Transaction
    @Query("SELECT * FROM receipts ORDER BY createdAt DESC")
    abstract suspend fun getAllReceiptsWithItems(): List<ReceiptWithItems>

    @Query("DELETE FROM shopping_items")
    abstract suspend fun deleteAllItems()

    @Query("DELETE FROM receipts")
    abstract suspend fun deleteAllReceipts()

    @Insert
    abstract suspend fun insertItems(items: List<ShoppingItemEntity>)

    @Insert
    abstract suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert
    abstract suspend fun insertReceiptItems(items: List<ReceiptItemEntity>)

    @Transaction
    open suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
    ) {
        deleteAllItems()
        deleteAllReceipts()
        insertItems(items)
        receipts.forEach { (receipt, receiptItems) ->
            val receiptId = insertReceipt(receipt)
            insertReceiptItems(receiptItems.map { it.copy(receiptId = receiptId) })
        }
    }
}

interface BackupStore {
    suspend fun loadItems(): List<ShoppingItemEntity>

    suspend fun loadReceipts(): List<ReceiptWithItems>

    suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
    )
}

class RoomBackupStore(private val dao: BackupDao) : BackupStore {
    override suspend fun loadItems(): List<ShoppingItemEntity> = dao.getAllItems()

    override suspend fun loadReceipts(): List<ReceiptWithItems> = dao.getAllReceiptsWithItems()

    override suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
    ) {
        dao.replaceAll(items, receipts)
    }
}