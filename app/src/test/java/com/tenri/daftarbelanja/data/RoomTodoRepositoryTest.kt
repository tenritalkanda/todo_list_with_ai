package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomTodoRepositoryTest {
    @Test
    fun addListTrimsAndNormalizesTitle() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })

        val list = repository.addList("  Rumah Tangga  ")

        assertEquals("Rumah Tangga", list.title)
        assertEquals("rumah tangga", list.normalizedTitle)
        assertNull(list.coverPhotoPath)
        assertEquals(1_000L, list.createdAt)
        assertEquals(1_000L, list.updatedAt)
    }

    @Test
    fun addListRejectsBlankTitle() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })

        val result = runCatching { repository.addList("   ") }

        assertTrue(result.isFailure)
    }

    @Test
    fun addTaskCreatesUndoneTaskInList() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val list = repository.addList("Rumah Tangga")

        val task = repository.addTask(list.id, "  Cuci Piring  ")

        assertEquals(list.id, task.listId)
        assertEquals("Cuci Piring", task.title)
        assertEquals("cuci piring", task.normalizedTitle)
        assertFalse(task.isDone)
        assertNull(task.photoPath)
    }

    @Test
    fun addTaskRejectsBlankTitle() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val list = repository.addList("Rumah Tangga")

        val result = runCatching { repository.addTask(list.id, "  ") }

        assertTrue(result.isFailure)
    }

    @Test
    fun updateListRenamesAndRecomputesNormalizedTitle() = runTest {
        var tick = 1_000L
        val repository = RoomTodoRepository(FakeTodoDao(), now = { tick })
        val list = repository.addList("Rumah Tangga")
        tick = 2_000L

        val updated = repository.updateList(list.copy(title = "  Kantor  "))

        assertTrue(updated)
        val stored = repository.getLists().single()
        assertEquals("Kantor", stored.title)
        assertEquals("kantor", stored.normalizedTitle)
        assertEquals(2_000L, stored.updatedAt)
        assertEquals(1_000L, stored.createdAt)
    }

    @Test
    fun updateTaskPreservesPhotoPathAndTogglesDone() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val list = repository.addList("Rumah Tangga")
        val task = repository.addTask(list.id, "Cuci piring")
        val withPhoto = task.copy(photoPath = "photo-abc.jpg", isDone = true)

        assertTrue(repository.updateTask(withPhoto))

        val stored = repository.getTasks(list.id).single()
        assertEquals("photo-abc.jpg", stored.photoPath)
        assertTrue(stored.isDone)
    }

    @Test
    fun updateListReturnsFalseWhenMissing() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val missing = TodoListEntity(
            id = 99,
            title = "Kantor",
            normalizedTitle = "kantor",
            coverPhotoPath = null,
            createdAt = 1L,
            updatedAt = 1L,
        )

        assertFalse(repository.updateList(missing))
    }

    @Test
    fun deleteListRemovesItFromRepository() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val list = repository.addList("Rumah Tangga")

        assertTrue(repository.deleteList(list.id))
        assertTrue(repository.getLists().isEmpty())
    }

    @Test
    fun deleteTaskRemovesOnlyThatTask() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val list = repository.addList("Rumah Tangga")
        val first = repository.addTask(list.id, "Cuci piring")
        repository.addTask(list.id, "Buang sampah")

        assertTrue(repository.deleteTask(first.id))

        val remaining = repository.getTasks(list.id)
        assertEquals(1, remaining.size)
        assertEquals("Buang sampah", remaining.single().title)
    }

    @Test
    fun observeTasksExposesOnlyTasksOfThatList() = runTest {
        val repository = RoomTodoRepository(FakeTodoDao(), now = { 1_000L })
        val first = repository.addList("Rumah Tangga")
        val second = repository.addList("Kantor")
        repository.addTask(first.id, "Cuci piring")
        repository.addTask(second.id, "Kirim invoice")

        val tasks = repository.observeTasks(first.id).first()

        assertEquals(1, tasks.size)
        assertEquals("Cuci piring", tasks.single().title)
    }

    private class FakeTodoDao : TodoDao {
        private val lists = MutableStateFlow<List<TodoListEntity>>(emptyList())
        private val tasks = MutableStateFlow<List<TodoTaskEntity>>(emptyList())
        private var nextId = 1L

        override fun observeLists(): Flow<List<TodoListEntity>> = lists

        override suspend fun getLists(): List<TodoListEntity> = lists.value

        override fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>> =
            MutableStateFlow(tasks.value.filter { it.listId == listId })

        override suspend fun getTasks(listId: Long): List<TodoTaskEntity> =
            tasks.value.filter { it.listId == listId }

        override fun observeAllTasks(): Flow<List<TodoTaskEntity>> = tasks

        override suspend fun insertList(list: TodoListEntity): Long {
            val id = nextId++
            lists.value = lists.value + list.copy(id = id)
            return id
        }

        override suspend fun insertTask(task: TodoTaskEntity): Long {
            val id = nextId++
            tasks.value = tasks.value + task.copy(id = id)
            return id
        }

        override suspend fun updateList(list: TodoListEntity): Int {
            val index = lists.value.indexOfFirst { it.id == list.id }
            if (index == -1) return 0
            lists.value = lists.value.toMutableList().also { it[index] = list }
            return 1
        }

        override suspend fun updateTask(task: TodoTaskEntity): Int {
            val index = tasks.value.indexOfFirst { it.id == task.id }
            if (index == -1) return 0
            tasks.value = tasks.value.toMutableList().also { it[index] = task }
            return 1
        }

        override suspend fun deleteListById(id: Long): Int {
            val before = lists.value.size
            lists.value = lists.value.filterNot { it.id == id }
            if (before != lists.value.size) {
                // Cascade seperti FK SQLite: task dalam list ikut terhapus.
                tasks.value = tasks.value.filterNot { it.listId == id }
            }
            return before - lists.value.size
        }

        override suspend fun deleteTaskById(id: Long): Int {
            val before = tasks.value.size
            tasks.value = tasks.value.filterNot { it.id == id }
            return before - tasks.value.size
        }
    }
}
