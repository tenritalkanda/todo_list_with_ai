package com.tenri.daftarbelanja.nlu

import com.tenri.daftarbelanja.data.TodoListEntity
import com.tenri.daftarbelanja.data.TodoRepository
import com.tenri.daftarbelanja.data.TodoTaskEntity
import com.tenri.daftarbelanja.data.collapseWhitespace
import com.tenri.daftarbelanja.data.normalizeItemName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoCommandExecutorTest {
    @Test
    fun addMultipleTasksAddsAll() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Add(listOf("cuci piring", "buang sampah"))),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(2, repository.tasks.value.size)
        assertEquals("2 tugas ditambahkan.", (result as CommandResult.Success).message)
    }

    @Test
    fun addSingleListUsesListWording() = runTest {
        val repository = FakeTodoRepository()
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnLists(
            listOf(TodoAction.Add(listOf("Rumah Tangga"))),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(1, repository.lists.value.size)
        assertEquals("Rumah Tangga ditambahkan.", (result as CommandResult.Success).message)
    }

    @Test
    fun markTaskDoneTogglesStatus() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Update(targetName = "cuci piring", isDone = true)),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertTrue(repository.tasks.value.single().isDone)
        assertEquals("Cuci piring ditandai selesai.", (result as CommandResult.Success).message)
    }

    @Test
    fun unmarkTaskReturnsToUndone() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring", isDone = true)
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Update(targetName = "cuci piring", isDone = false)),
            lastAffectedTitle = null,
        )

        assertFalse(repository.tasks.value.single().isDone)
        assertEquals("Cuci piring dikembalikan ke belum selesai.", (result as CommandResult.Success).message)
    }

    @Test
    fun renameListChangesTitle() = runTest {
        val repository = FakeTodoRepository()
        repository.seedList("Rumah")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnLists(
            listOf(TodoAction.Update(targetName = "rumah", newName = "Rumah Tangga")),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals("Rumah Tangga", repository.lists.value.single().title)
    }

    @Test
    fun updateWithoutTargetUsesLastAffected() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Update(targetName = null, isDone = true)),
            lastAffectedTitle = "cuci piring",
        )

        assertTrue(repository.tasks.value.single().isDone)
    }

    @Test
    fun ambiguousUpdateDoesNotMutateAnything() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring dapur")
        repository.seedTask(listId, "cuci piring kamar mandi")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Update(targetName = "cuci piring", isDone = true)),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Clarification)
        assertFalse(repository.tasks.value[0].isDone)
        assertFalse(repository.tasks.value[1].isDone)
    }

    @Test
    fun deleteAllMatchesRemovesDuplicates() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring")
        repository.seedTask(listId, "cuci piring")
        repository.seedTask(listId, "buang sampah")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Delete(targetName = "cuci piring", allMatches = true)),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertEquals(listOf("buang sampah"), repository.tasks.value.map { it.title })
    }

    @Test
    fun readTasksReportsOnlyUndone() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring", isDone = true)
        repository.seedTask(listId, "buang sampah")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(listId, listOf(TodoAction.Read), lastAffectedTitle = null)

        assertEquals("Tugas belum selesai: Buang sampah.", (result as CommandResult.Success).message)
    }

    @Test
    fun searchReportsDoneStatus() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring", isDone = true)
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Search(targetName = "cuci")),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Success)
        assertTrue((result as CommandResult.Success).message.contains("sudah selesai"))
    }

    @Test
    fun missingTargetProducesClarification() = runTest {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnTasks(
            listId,
            listOf(TodoAction.Update(targetName = "cuci piring", isDone = true)),
            lastAffectedTitle = null,
        )

        assertTrue(result is CommandResult.Clarification)
        assertTrue((result as CommandResult.Clarification).message.contains("tidak ditemukan"))
    }

    @Test
    fun readListsReportsListTitles() = runTest {
        val repository = FakeTodoRepository()
        repository.seedList("Rumah Tangga")
        repository.seedList("Kantor")
        val executor = TodoCommandExecutor(repository)

        val result = executor.executeOnLists(listOf(TodoAction.Read), lastAffectedTitle = null)

        assertEquals("Daftar tugas: Rumah Tangga, Kantor.", (result as CommandResult.Success).message)
    }

    private fun todoListEntity(id: Long, title: String) = TodoListEntity(
        id = id,
        title = title,
        normalizedTitle = normalizeItemName(title),
        coverPhotoPath = null,
        createdAt = 1L,
        updatedAt = 1L,
    )

    private class FakeTodoRepository : TodoRepository {
        val lists = MutableStateFlow<List<TodoListEntity>>(emptyList())
        val tasks = MutableStateFlow<List<TodoTaskEntity>>(emptyList())
        private var nextId = 1L

        fun seedList(title: String): Long {
            val id = nextId++
            lists.value = lists.value + TodoListEntity(
                id = id,
                title = title,
                normalizedTitle = normalizeItemName(title),
                coverPhotoPath = null,
                createdAt = 1L,
                updatedAt = 1L,
            )
            return id
        }

        fun seedTask(listId: Long, title: String, isDone: Boolean = false): Long {
            val id = nextId++
            tasks.value = tasks.value + TodoTaskEntity(
                id = id,
                listId = listId,
                title = title,
                normalizedTitle = normalizeItemName(title),
                photoPath = null,
                isDone = isDone,
                createdAt = 1L,
                updatedAt = 1L,
            )
            return id
        }

        override fun observeLists(): Flow<List<TodoListEntity>> = lists

        override fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>> =
            MutableStateFlow(tasks.value.filter { it.listId == listId })

        override suspend fun getLists(): List<TodoListEntity> = lists.value

        override suspend fun getTasks(listId: Long): List<TodoTaskEntity> =
            tasks.value.filter { it.listId == listId }

        override fun observeAllTasks(): Flow<List<TodoTaskEntity>> = tasks

        override suspend fun addList(title: String): TodoListEntity {
            val clean = collapseWhitespace(title)
            val id = nextId++
            val list = TodoListEntity(id, clean, normalizeItemName(clean), null, 1L, 1L)
            lists.value = lists.value + list
            return list
        }

        override suspend fun updateList(list: TodoListEntity): Boolean {
            val index = lists.value.indexOfFirst { it.id == list.id }
            if (index == -1) return false
            lists.value = lists.value.toMutableList().also {
                it[index] = list.copy(normalizedTitle = normalizeItemName(list.title))
            }
            return true
        }

        override suspend fun deleteList(id: Long): Boolean {
            val before = lists.value.size
            lists.value = lists.value.filterNot { it.id == id }
            tasks.value = tasks.value.filterNot { it.listId == id }
            return before != lists.value.size
        }

        override suspend fun addTask(listId: Long, title: String): TodoTaskEntity {
            val clean = collapseWhitespace(title)
            val id = nextId++
            val task = TodoTaskEntity(id, listId, clean, normalizeItemName(clean), null, false, 1L, 1L)
            tasks.value = tasks.value + task
            return task
        }

        override suspend fun updateTask(task: TodoTaskEntity): Boolean {
            val index = tasks.value.indexOfFirst { it.id == task.id }
            if (index == -1) return false
            tasks.value = tasks.value.toMutableList().also {
                it[index] = task.copy(normalizedTitle = normalizeItemName(task.title))
            }
            return true
        }

        override suspend fun deleteTask(id: Long): Boolean {
            val before = tasks.value.size
            tasks.value = tasks.value.filterNot { it.id == id }
            return before != tasks.value.size
        }
    }
}
