package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.FakePhotoStore
import com.tenri.daftarbelanja.data.TodoListEntity
import com.tenri.daftarbelanja.data.TodoRepository
import com.tenri.daftarbelanja.data.TodoTaskEntity
import com.tenri.daftarbelanja.data.collapseWhitespace
import com.tenri.daftarbelanja.data.normalizeItemName
import com.tenri.daftarbelanja.nlu.ParsedTodoNlu
import com.tenri.daftarbelanja.nlu.TodoAction
import com.tenri.daftarbelanja.nlu.TodoCommandLevel
import com.tenri.daftarbelanja.nlu.TodoNluEngine
import com.tenri.daftarbelanja.nlu.TodoNluInference
import com.tenri.daftarbelanja.security.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TodoViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun listsStateExposesRepositoryListsWithProgress() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring", isDone = true)
        repository.seedTask(listId, "buang sampah")
        val viewModel = TodoViewModel(repository, FakeApiKeyStore())
        backgroundScope.launch { viewModel.listsState.collect { } }
        advanceUntilIdle()

        val state = viewModel.listsState.value

        assertFalse(state.isLoading)
        val summary = state.lists.single()
        assertEquals("Rumah Tangga", summary.list.title)
        assertEquals(2, summary.totalCount)
        assertEquals(1, summary.doneCount)
    }

    @Test
    fun selectingListExposesItsTasks() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring")
        val viewModel = TodoViewModel(repository, FakeApiKeyStore())

        viewModel.selectList(listId)
        advanceUntilIdle()

        assertEquals(listId, viewModel.selectedListId.value)
        assertEquals(listOf("cuci piring"), viewModel.tasksState.value.tasks.map { it.title })
    }

    @Test
    fun clearingSelectionHidesTasks() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring")
        val viewModel = TodoViewModel(repository, FakeApiKeyStore())
        viewModel.selectList(listId)
        advanceUntilIdle()

        viewModel.selectList(null)
        advanceUntilIdle()

        assertNull(viewModel.selectedListId.value)
        assertTrue(viewModel.tasksState.value.tasks.isEmpty())
    }

    @Test
    fun setDoneTogglesTaskInRepository() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        val taskId = repository.seedTask(listId, "cuci piring")
        val viewModel = TodoViewModel(repository, FakeApiKeyStore())
        val task = repository.tasks.value.single()

        viewModel.setDone(task, true)
        advanceUntilIdle()

        assertTrue(repository.tasks.value.single().isDone)
    }

    @Test
    fun deleteTaskAlsoDeletesItsPhotoFile() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val photoStore = FakePhotoStore()
        val listId = repository.seedList("Rumah Tangga")
        val photoName = photoStore.save(byteArrayOf(1, 2, 3))
        repository.seedTask(listId, "cuci piring", photoPath = photoName)
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val task = repository.tasks.value.single()

        viewModel.deleteTask(task)
        advanceUntilIdle()

        assertTrue(repository.tasks.value.isEmpty())
        assertNull(photoStore.read(photoName))
    }

    @Test
    fun deleteListDeletesCoverAndAllTaskPhotos() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val photoStore = FakePhotoStore()
        val coverName = photoStore.save(byteArrayOf(9))
        val taskPhotoName = photoStore.save(byteArrayOf(8))
        val listId = repository.seedList("Rumah Tangga", coverPhotoPath = coverName)
        repository.seedTask(listId, "cuci piring", photoPath = taskPhotoName)
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val list = repository.lists.value.single()

        viewModel.deleteList(list)
        advanceUntilIdle()

        assertTrue(repository.lists.value.isEmpty())
        assertTrue(repository.tasks.value.isEmpty())
        assertNull(photoStore.read(coverName))
        assertNull(photoStore.read(taskPhotoName))
    }

    @Test
    fun addTaskWithPhotoSavesBytesAndAttachesToTask() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val photoStore = FakePhotoStore()
        val listId = repository.seedList("Rumah Tangga")
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        viewModel.selectList(listId)
        advanceUntilIdle()

        viewModel.addTask("cuci piring", photoBytes = byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val task = repository.tasks.value.single()
        assertNotNull(task.photoPath)
        assertEquals(listOf(1.toByte(), 2.toByte(), 3.toByte()), photoStore.read(task.photoPath!!)!!.toList())
    }

    @Test
    fun replacingTaskPhotoDeletesOldFile() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val photoStore = FakePhotoStore()
        val listId = repository.seedList("Rumah Tangga")
        val oldPhoto = photoStore.save(byteArrayOf(1))
        repository.seedTask(listId, "cuci piring", photoPath = oldPhoto)
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val task = repository.tasks.value.single()

        viewModel.attachTaskPhoto(task, byteArrayOf(2, 2, 2))
        advanceUntilIdle()

        assertNull(photoStore.read(oldPhoto))
        val updated = repository.tasks.value.single()
        assertEquals(listOf(2.toByte(), 2.toByte(), 2.toByte()), photoStore.read(updated.photoPath!!)!!.toList())
    }

    @Test
    fun removeTaskPhotoClearsPathAndDeletesFile() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val photoStore = FakePhotoStore()
        val listId = repository.seedList("Rumah Tangga")
        val photo = photoStore.save(byteArrayOf(1))
        repository.seedTask(listId, "cuci piring", photoPath = photo)
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), photoStore = photoStore)
        val task = repository.tasks.value.single()

        viewModel.removeTaskPhoto(task)
        advanceUntilIdle()

        assertNull(repository.tasks.value.single().photoPath)
        assertNull(photoStore.read(photo))
    }

    @Test
    fun commandWithoutSelectionRoutesToListsLevel() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val engine = FakeTodoNluEngine(ParsedTodoNlu.Actions(listOf(TodoAction.Add(listOf("Rumah Tangga")))))
        val viewModel = TodoViewModel(
            repository,
            FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") },
            todoNluEngine = engine,
        )

        viewModel.processTodoCommand("buat daftar rumah tangga")
        advanceUntilIdle()

        assertEquals(TodoCommandLevel.LISTS, engine.lastLevel)
        assertEquals(1, repository.lists.value.size)
        assertEquals("Rumah Tangga ditambahkan.", viewModel.commandState.value.message)
    }

    @Test
    fun commandWithSelectionRoutesToTasksLevelWithTaskContext() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val listId = repository.seedList("Rumah Tangga")
        repository.seedTask(listId, "cuci piring", isDone = true)
        val engine = FakeTodoNluEngine(ParsedTodoNlu.Actions(listOf(TodoAction.Add(listOf("buang sampah")))))
        val viewModel = TodoViewModel(
            repository,
            FakeApiKeyStore().apply { saveKey("ppe-sk-test-key-1234567890") },
            todoNluEngine = engine,
        )
        viewModel.selectList(listId)
        advanceUntilIdle()

        viewModel.processTodoCommand("tambah buang sampah")
        advanceUntilIdle()

        assertEquals(TodoCommandLevel.TASKS, engine.lastLevel)
        assertEquals(listOf("cuci piring (sudah selesai)"), engine.lastEntryNames)
        assertEquals(listOf("cuci piring", "buang sampah"), repository.tasks.value.map { it.title })
    }

    @Test
    fun commandWithoutApiKeyShowsErrorAndSkipsEngine() = runTest(dispatcher) {
        val repository = FakeTodoRepository()
        val engine = FakeTodoNluEngine(ParsedTodoNlu.Unknown)
        val viewModel = TodoViewModel(repository, FakeApiKeyStore(), todoNluEngine = engine)

        viewModel.processTodoCommand("tambah cuci piring")
        advanceUntilIdle()

        assertNull(engine.lastLevel)
        assertTrue(viewModel.commandState.value.message.orEmpty().contains("API key"))
    }

    private class FakeTodoNluEngine(private val parsed: ParsedTodoNlu) : TodoNluEngine {
        var lastLevel: TodoCommandLevel? = null
        var lastEntryNames: List<String>? = null

        override suspend fun parseTodoCommand(
            transcript: String,
            entryNames: List<String>,
            lastAffectedTitle: String?,
            previousClarification: String?,
            level: TodoCommandLevel,
        ): TodoNluInference {
            lastLevel = level
            lastEntryNames = entryNames
            return TodoNluInference(parsed, 10)
        }
    }

    private class FakeApiKeyStore : ApiKeyStore {
        var savedKey: String? = null

        override fun readKey(): String? = savedKey

        override fun saveKey(key: String) {
            savedKey = key
        }

        override fun clear() {
            savedKey = null
        }
    }

    private class FakeTodoRepository : TodoRepository {
        val lists = MutableStateFlow<List<TodoListEntity>>(emptyList())
        val tasks = MutableStateFlow<List<TodoTaskEntity>>(emptyList())
        private var nextId = 1L

        fun seedList(title: String, coverPhotoPath: String? = null): Long {
            val id = nextId++
            lists.value = lists.value + TodoListEntity(id, title, normalizeItemName(title), coverPhotoPath, 1L, 1L)
            return id
        }

        fun seedTask(listId: Long, title: String, isDone: Boolean = false, photoPath: String? = null): Long {
            val id = nextId++
            tasks.value = tasks.value + TodoTaskEntity(id, listId, title, normalizeItemName(title), photoPath, isDone, 1L, 1L)
            return id
        }

        override fun observeLists(): Flow<List<TodoListEntity>> = lists

        override fun observeTasks(listId: Long): Flow<List<TodoTaskEntity>> =
            MutableStateFlow(tasks.value.filter { it.listId == listId })

        override fun observeAllTasks(): Flow<List<TodoTaskEntity>> = tasks

        override suspend fun getLists(): List<TodoListEntity> = lists.value

        override suspend fun getTasks(listId: Long): List<TodoTaskEntity> =
            tasks.value.filter { it.listId == listId }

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
            lists.value = lists.value.toMutableList().also { it[index] = list }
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
            tasks.value = tasks.value.toMutableList().also { it[index] = task }
            return true
        }

        override suspend fun deleteTask(id: Long): Boolean {
            val before = tasks.value.size
            tasks.value = tasks.value.filterNot { it.id == id }
            return before != tasks.value.size
        }
    }
}
