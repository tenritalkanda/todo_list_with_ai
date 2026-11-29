package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow

/**
 * Satu-satunya pintu baca/tulis daftar tugas — validasi dipusatkan di sini
 * supaya semua jalur input (suara, manual, restore backup) lewat aturan yang sama.
 */
interface TodoRepository {
    fun observeLists(): Flow<List<TodoListEntity>>

    fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>>

    fun observeAllTasks(): Flow<List<TodoTaskEntity>>

    suspend fun getLists(): List<TodoListEntity>

    suspend fun getTasks(listId: Long): List<TodoTaskEntity>

    suspend fun addList(title: String): TodoListEntity

    suspend fun updateList(list: TodoListEntity): Boolean

    suspend fun deleteList(id: Long): Boolean

    suspend fun addTask(listId: Long, title: String): TodoTaskEntity

    suspend fun updateTask(task: TodoTaskEntity): Boolean

    suspend fun deleteTask(id: Long): Boolean
}

class RoomTodoRepository(
    private val dao: TodoDao,
    private val now: () -> Long = System::currentTimeMillis,
) : TodoRepository {
    override fun observeLists(): Flow<List<TodoListEntity>> = dao.observeLists()

    override fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>> = dao.observeTasks(listId)

    override fun observeAllTasks(): Flow<List<TodoTaskEntity>> = dao.observeAllTasks()

    override suspend fun getLists(): List<TodoListEntity> = dao.getLists()

    override suspend fun getTasks(listId: Long): List<TodoTaskEntity> = dao.getTasks(listId)

    override suspend fun addList(title: String): TodoListEntity {
        val cleanTitle = cleanTitle(title)
        val timestamp = now()
        val list = TodoListEntity(
            title = cleanTitle,
            normalizedTitle = normalizeItemName(cleanTitle),
            coverPhotoPath = null,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        val id = dao.insertList(list)
        return list.copy(id = id)
    }

    override suspend fun updateList(list: TodoListEntity): Boolean {
        val cleanTitle = cleanTitle(list.title)
        val updated = list.copy(
            title = cleanTitle,
            normalizedTitle = normalizeItemName(cleanTitle),
            updatedAt = now(),
        )
        return dao.updateList(updated) > 0
    }

    override suspend fun deleteList(id: Long): Boolean = dao.deleteListById(id) > 0

    override suspend fun addTask(listId: Long, title: String): TodoTaskEntity {
        val cleanTitle = cleanTitle(title)
        val timestamp = now()
        val task = TodoTaskEntity(
            listId = listId,
            title = cleanTitle,
            normalizedTitle = normalizeItemName(cleanTitle),
            photoPath = null,
            isDone = false,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        val id = dao.insertTask(task)
        return task.copy(id = id)
    }

    override suspend fun updateTask(task: TodoTaskEntity): Boolean {
        val cleanTitle = cleanTitle(task.title)
        val updated = task.copy(
            title = cleanTitle,
            normalizedTitle = normalizeItemName(cleanTitle),
            updatedAt = now(),
        )
        return dao.updateTask(updated) > 0
    }

    override suspend fun deleteTask(id: Long): Boolean = dao.deleteTaskById(id) > 0

    private fun cleanTitle(title: String): String {
        val cleaned = collapseWhitespace(title)
        require(cleaned.isNotEmpty()) { "Judul tidak boleh kosong" }
        return cleaned
    }
}
