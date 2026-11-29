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
    @Query("SELECT * FROM todo_lists ORDER BY createdAt ASC")
    abstract suspend fun getAllTodoListsWithTasks(): List<TodoListWithTasks>

    @Query("DELETE FROM todo_tasks")
    abstract suspend fun deleteAllTodoTasks()

    @Query("DELETE FROM todo_lists")
    abstract suspend fun deleteAllTodoLists()

    @Insert
    abstract suspend fun insertTodoList(list: TodoListEntity): Long

    @Insert
    abstract suspend fun insertTodoTasks(tasks: List<TodoTaskEntity>)

    // Restore hapus semua data lama sebelum insert — tanpa transaksi,
    // kegagalan di tengah jalan meninggalkan database kosong.
    @Transaction
    open suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
        todoLists: List<Pair<TodoListEntity, List<TodoTaskEntity>>>,
    ) {
        deleteAllTodoTasks()
        deleteAllTodoLists()
        deleteAllItems()
        deleteAllReceipts()
        insertItems(items)
        receipts.forEach { (receipt, receiptItems) ->
            val receiptId = insertReceipt(receipt)
            insertReceiptItems(receiptItems.map { it.copy(receiptId = receiptId) })
        }
        todoLists.forEach { (list, tasks) ->
            val listId = insertTodoList(list)
            insertTodoTasks(tasks.map { it.copy(listId = listId) })
        }
    }
}

/** Akses baca/tulis penuh ke semua tabel untuk kebutuhan backup dan restore. */
interface BackupStore {
    suspend fun loadItems(): List<ShoppingItemEntity>

    suspend fun loadReceipts(): List<ReceiptWithItems>

    suspend fun loadTodoLists(): List<TodoListWithTasks>

    suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
        todoLists: List<Pair<TodoListEntity, List<TodoTaskEntity>>>,
    )
}

class RoomBackupStore(private val dao: BackupDao) : BackupStore {
    override suspend fun loadItems(): List<ShoppingItemEntity> = dao.getAllItems()

    override suspend fun loadReceipts(): List<ReceiptWithItems> = dao.getAllReceiptsWithItems()

    override suspend fun loadTodoLists(): List<TodoListWithTasks> = dao.getAllTodoListsWithTasks()

    override suspend fun replaceAll(
        items: List<ShoppingItemEntity>,
        receipts: List<Pair<ReceiptEntity, List<ReceiptItemEntity>>>,
        todoLists: List<Pair<TodoListEntity, List<TodoTaskEntity>>>,
    ) {
        dao.replaceAll(items, receipts, todoLists)
    }
}