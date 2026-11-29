package com.tenri.daftarbelanja.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TodoDao {
    @Query("SELECT * FROM todo_lists ORDER BY createdAt ASC")
    fun observeLists(): Flow<List<TodoListEntity>>

    @Query("SELECT * FROM todo_lists ORDER BY createdAt ASC")
    suspend fun getLists(): List<TodoListEntity>

    @Query("SELECT * FROM todo_tasks WHERE listId = :listId ORDER BY isDone ASC, createdAt ASC")
    fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>>

    @Query("SELECT * FROM todo_tasks WHERE listId = :listId ORDER BY isDone ASC, createdAt ASC")
    suspend fun getTasks(listId: Long): List<TodoTaskEntity>

    @Query("SELECT * FROM todo_tasks ORDER BY isDone ASC, createdAt ASC")
    fun observeAllTasks(): Flow<List<TodoTaskEntity>>

    @Insert
    suspend fun insertList(list: TodoListEntity): Long

    @Insert
    suspend fun insertTask(task: TodoTaskEntity): Long

    @Update
    suspend fun updateList(list: TodoListEntity): Int

    @Update
    suspend fun updateTask(task: TodoTaskEntity): Int

    @Query("DELETE FROM todo_lists WHERE id = :id")
    suspend fun deleteListById(id: Long): Int

    @Query("DELETE FROM todo_tasks WHERE id = :id")
    suspend fun deleteTaskById(id: Long): Int
}
