package com.tenri.daftarbelanja.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenri.daftarbelanja.data.PhotoStore
import com.tenri.daftarbelanja.data.TodoListEntity
import com.tenri.daftarbelanja.data.TodoRepository
import com.tenri.daftarbelanja.data.TodoTaskEntity
import com.tenri.daftarbelanja.nlu.CommandResult
import com.tenri.daftarbelanja.nlu.ParsedTodoNlu
import com.tenri.daftarbelanja.nlu.TodoCommandExecutor
import com.tenri.daftarbelanja.nlu.TodoCommandLevel
import com.tenri.daftarbelanja.nlu.TodoNluEngine
import com.tenri.daftarbelanja.security.ApiKeyStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodoListSummary(
    val list: TodoListEntity,
    val totalCount: Int,
    val doneCount: Int,
)

data class TodoListsUiState(
    val lists: List<TodoListSummary> = emptyList(),
    val isLoading: Boolean = true,
)

data class TodoTasksUiState(
    val tasks: List<TodoTaskEntity> = emptyList(),
    val isLoading: Boolean = true,
)

/**
 * State holder tab Tugas. Routing AI mengikuti level layar aktif: overview
 * (belum ada list terpilih) bicara soal daftar, detail bicara soal tugas.
 * Foto dikelola lewat [PhotoStore]; DB hanya menyimpan nama filenya.
 */
class TodoViewModel(
    private val repository: TodoRepository,
    private val apiKeyStore: ApiKeyStore,
    private val todoNluEngine: TodoNluEngine? = null,
    private val photoStore: PhotoStore? = null,
) : ViewModel() {
    private val commandExecutor = TodoCommandExecutor(repository)
    private var lastAffectedListTitle: String? = null
    private var lastAffectedTaskTitle: String? = null
    private var previousClarification: String? = null

    val listsState: StateFlow<TodoListsUiState> = combine(
        repository.observeLists(),
        repository.observeAllTasks(),
    ) { lists, allTasks ->
        TodoListsUiState(
            lists = lists.map { list ->
                val tasks = allTasks.filter { it.listId == list.id }
                TodoListSummary(
                    list = list,
                    totalCount = tasks.size,
                    doneCount = tasks.count { it.isDone },
                )
            },
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodoListsUiState(),
    )

    private val _selectedListId = MutableStateFlow<Long?>(null)
    val selectedListId: StateFlow<Long?> = _selectedListId.asStateFlow()

    private val _tasksState = MutableStateFlow(TodoTasksUiState())
    val tasksState: StateFlow<TodoTasksUiState> = _tasksState.asStateFlow()
    private var tasksJob: Job? = null

    private val _apiKeyConfigured = MutableStateFlow(false)
    val apiKeyConfigured: StateFlow<Boolean> = _apiKeyConfigured.asStateFlow()

    private val _commandState = MutableStateFlow(CommandUiState())
    val commandState: StateFlow<CommandUiState> = _commandState.asStateFlow()

    init {
        val key = apiKeyStore.readKey()
        _apiKeyConfigured.value = !key.isNullOrBlank()
    }

    fun selectList(id: Long?) {
        _selectedListId.value = id
        tasksJob?.cancel()
        if (id == null) {
            _tasksState.value = TodoTasksUiState(tasks = emptyList(), isLoading = false)
            return
        }
        tasksJob = viewModelScope.launch {
            repository.observeTasks(id).collect { tasks ->
                _tasksState.value = TodoTasksUiState(tasks = tasks, isLoading = false)
            }
        }
    }

    fun setDone(task: TodoTaskEntity, done: Boolean) {
        viewModelScope.launch {
            repository.updateTask(task.copy(isDone = done))
        }
    }

    fun deleteTask(task: TodoTaskEntity) {
        viewModelScope.launch {
            if (repository.deleteTask(task.id)) {
                task.photoPath?.let { photoStore?.delete(it) }
            }
        }
    }

    fun deleteList(list: TodoListEntity) {
        viewModelScope.launch {
            val photos = mutableListOf<String>()
            list.coverPhotoPath?.let(photos::add)
            photos += repository.getTasks(list.id).mapNotNull { it.photoPath }
            if (repository.deleteList(list.id)) {
                photos.forEach { photoStore?.delete(it) }
                if (_selectedListId.value == list.id) selectList(null)
            }
        }
    }

    fun addList(title: String, photoBytes: ByteArray?) {
        viewModelScope.launch {
            val list = repository.addList(title.trim())
            val photo = photoBytes?.let { photoStore?.save(it) }
            if (photo != null) {
                repository.updateList(list.copy(coverPhotoPath = photo))
            }
        }
    }

    fun editList(list: TodoListEntity, title: String) {
        viewModelScope.launch {
            repository.updateList(list.copy(title = title.trim()))
        }
    }

    fun addTask(title: String, photoBytes: ByteArray?) {
        val listId = _selectedListId.value ?: return
        viewModelScope.launch {
            val task = repository.addTask(listId, title.trim())
            val photo = photoBytes?.let { photoStore?.save(it) }
            if (photo != null) {
                repository.updateTask(task.copy(photoPath = photo))
            }
        }
    }

    fun editTask(task: TodoTaskEntity, title: String) {
        viewModelScope.launch {
            repository.updateTask(task.copy(title = title.trim()))
        }
    }

    fun attachListCover(list: TodoListEntity, bytes: ByteArray) {
        val store = photoStore ?: return
        viewModelScope.launch {
            store.attachPhoto(bytes, list.coverPhotoPath) { name ->
                repository.updateList(list.copy(coverPhotoPath = name))
            }
        }
    }

    fun removeListCover(list: TodoListEntity) {
        val store = photoStore ?: return
        viewModelScope.launch {
            store.detachPhoto(list.coverPhotoPath) {
                repository.updateList(list.copy(coverPhotoPath = null))
            }
        }
    }

    fun attachTaskPhoto(task: TodoTaskEntity, bytes: ByteArray) {
        val store = photoStore ?: return
        viewModelScope.launch {
            store.attachPhoto(bytes, task.photoPath) { name ->
                repository.updateTask(task.copy(photoPath = name))
            }
        }
    }

    fun removeTaskPhoto(task: TodoTaskEntity) {
        val store = photoStore ?: return
        viewModelScope.launch {
            store.detachPhoto(task.photoPath) {
                repository.updateTask(task.copy(photoPath = null))
            }
        }
    }

    fun dismissCommandMessage() {
        _commandState.update { it.copy(message = null) }
    }

    fun processTodoCommand(
        rawText: String,
        sttLatencyMs: Long? = null,
        sttEngine: String? = null,
    ) {
        val transcript = rawText.trim()
        if (transcript.isEmpty()) return
        if (!_apiKeyConfigured.value) {
            _commandState.value = CommandUiState(
                transcript = transcript,
                message = "Coding Portal API key belum diatur.",
                isClarification = true,
            )
            return
        }
        val engine = todoNluEngine ?: return
        val listId = _selectedListId.value
        val level = if (listId == null) TodoCommandLevel.LISTS else TodoCommandLevel.TASKS
        _commandState.update {
            it.copy(transcript = transcript, isProcessing = true, message = null)
        }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val inference = try {
                val entryNames = if (level == TodoCommandLevel.LISTS) {
                    repository.getLists().map { it.title }
                } else {
                    repository.getTasks(listId!!).map { task ->
                        if (task.isDone) "${task.title} (sudah selesai)" else task.title
                    }
                }
                engine.parseTodoCommand(
                    transcript = transcript,
                    entryNames = entryNames,
                    lastAffectedTitle = if (level == TodoCommandLevel.LISTS) {
                        lastAffectedListTitle
                    } else {
                        lastAffectedTaskTitle
                    },
                    previousClarification = previousClarification,
                    level = level,
                )
            } catch (error: Exception) {
                _commandState.value = CommandUiState(
                    transcript = transcript,
                    message = "AI lagi error. Coba lagi bentar ya.",
                    latencyMs = System.currentTimeMillis() - startedAt,
                    sttLatencyMs = sttLatencyMs,
                    sttEngine = sttEngine,
                )
                previousClarification = null
                return@launch
            }
            when (val parsed = inference.parsed) {
                is ParsedTodoNlu.Actions -> {
                    val result = if (level == TodoCommandLevel.LISTS) {
                        commandExecutor.executeOnLists(parsed.actions, lastAffectedListTitle)
                    } else {
                        commandExecutor.executeOnTasks(listId!!, parsed.actions, lastAffectedTaskTitle)
                    }
                    applyResult(result, transcript, inference.totalTokens, startedAt, sttLatencyMs, sttEngine)
                }
                is ParsedTodoNlu.Clarification -> {
                    previousClarification = parsed.message
                    _commandState.value = CommandUiState(
                        transcript = transcript,
                        message = parsed.message,
                        isClarification = true,
                        latencyMs = System.currentTimeMillis() - startedAt,
                        totalTokens = inference.totalTokens,
                        sttLatencyMs = sttLatencyMs,
                        sttEngine = sttEngine,
                    )
                }
                ParsedTodoNlu.Unknown -> {
                    previousClarification = null
                    _commandState.value = CommandUiState(
                        transcript = transcript,
                        message = "Aku nggak paham maksudnya. Coba diulang ya.",
                        isClarification = true,
                        latencyMs = System.currentTimeMillis() - startedAt,
                        totalTokens = inference.totalTokens,
                        sttLatencyMs = sttLatencyMs,
                        sttEngine = sttEngine,
                    )
                }
            }
        }
    }

    private fun applyResult(
        result: CommandResult,
        transcript: String,
        totalTokens: Int?,
        startedAt: Long,
        sttLatencyMs: Long?,
        sttEngine: String?,
    ) {
        if (result is CommandResult.Success) {
            if (_selectedListId.value == null) {
                lastAffectedListTitle = result.lastAffectedName ?: lastAffectedListTitle
            } else {
                lastAffectedTaskTitle = result.lastAffectedName ?: lastAffectedTaskTitle
            }
        }
        previousClarification = (result as? CommandResult.Clarification)?.message
        _commandState.value = CommandUiState(
            transcript = transcript,
            message = result.message,
            isClarification = result is CommandResult.Clarification,
            latencyMs = System.currentTimeMillis() - startedAt,
            totalTokens = totalTokens,
            sttLatencyMs = sttLatencyMs,
            sttEngine = sttEngine,
        )
    }

    companion object {
        fun factory(
            repository: TodoRepository,
            apiKeyStore: ApiKeyStore,
            todoNluEngine: TodoNluEngine? = null,
                    photoStore: PhotoStore? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                TodoViewModel(
                    repository,
                    apiKeyStore,
                    todoNluEngine,
                    photoStore,
                )
            }
        }
    }
}
