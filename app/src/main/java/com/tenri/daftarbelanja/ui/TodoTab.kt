package com.tenri.daftarbelanja.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenri.daftarbelanja.data.TodoListEntity
import com.tenri.daftarbelanja.data.TodoTaskEntity
import com.tenri.daftarbelanja.data.collapseWhitespace

internal sealed interface TodoListEditorTarget {
    data object Add : TodoListEditorTarget
    data class Edit(val list: TodoListEntity) : TodoListEditorTarget
}

internal sealed interface TodoTaskEditorTarget {
    data object Add : TodoTaskEditorTarget
    data class Edit(val task: TodoTaskEntity) : TodoTaskEditorTarget
}

/**
 * Tab Tugas: overview berisi kartu daftar, detail berisi tugas di dalamnya.
 * Level layar menentukan konteks perintah AI — bukan tebakan model.
 */
@Composable
internal fun TodoTab(
    viewModel: TodoViewModel,
    addSignal: Int,
    voiceStartSignal: Int,
    focusSignal: Int,
    onSignalConsumed: () -> Unit,
    isVoiceCapturing: Boolean,
    onVoiceCaptureChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listsState by viewModel.listsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val selectedListId by viewModel.selectedListId.collectAsStateWithLifecycle()
    val commandState by viewModel.commandState.collectAsStateWithLifecycle()
    val apiKeyConfigured by viewModel.apiKeyConfigured.collectAsStateWithLifecycle()
    val commandFieldState = androidx.compose.foundation.text.input.rememberTextFieldState()

    var listEditorTarget by remember { mutableStateOf<TodoListEditorTarget?>(null) }
    var taskEditorTarget by remember { mutableStateOf<TodoTaskEditorTarget?>(null) }

    LaunchedEffect(addSignal) {
        if (addSignal > 0) {
            if (selectedListId == null) {
                listEditorTarget = TodoListEditorTarget.Add
            } else {
                taskEditorTarget = TodoTaskEditorTarget.Add
            }
        }
    }

    BackHandler(enabled = selectedListId != null) {
        viewModel.selectList(null)
    }

    val selectedList = listsState.lists.firstOrNull { it.list.id == selectedListId }?.list

    Column(modifier = modifier) {
        if (selectedListId != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.selectList(null) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali ke daftar",
                    )
                }
                Text(
                    text = selectedList?.title.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                selectedListId == null && listsState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }

                selectedListId == null && listsState.lists.isEmpty() -> EmptyTodoLists()

                selectedListId == null -> TodoListCards(
                    lists = listsState.lists,
                    onOpen = { viewModel.selectList(it.list.id) },
                    onEdit = { listEditorTarget = TodoListEditorTarget.Edit(it.list) },
                )

                tasksState.tasks.isEmpty() -> EmptyTodoTasks()

                else -> TodoTaskRows(
                    tasks = tasksState.tasks,
                    onDoneChanged = viewModel::setDone,
                    onDelete = viewModel::deleteTask,
                    onEdit = { taskEditorTarget = TodoTaskEditorTarget.Edit(it) },
                )
            }
        }

        CommandDock(
            commandState = commandState,
            apiKeyConfigured = apiKeyConfigured,
            isVoiceCapturing = isVoiceCapturing,
            enabled = apiKeyConfigured && !commandState.isProcessing && !isVoiceCapturing,
            fieldState = commandFieldState,
            voiceStartSignal = voiceStartSignal,
            focusSignal = focusSignal,
            onSignalConsumed = onSignalConsumed,
            onSubmit = { viewModel.processTodoCommand(it) },
            onDismissFeedback = viewModel::dismissCommandMessage,
            onVoiceCaptureChanged = onVoiceCaptureChanged,
            onTranscript = { transcript, sttLatencyMs, engineLabel ->
                viewModel.processTodoCommand(transcript, sttLatencyMs, engineLabel)
            },
        )
    }

    listEditorTarget?.let { target ->
        val freshList = (target as? TodoListEditorTarget.Edit)?.let { edit ->
            listsState.lists.firstOrNull { it.list.id == edit.list.id }?.list ?: edit.list
        }
        TodoEntryEditorDialog(
            titleLabel = "Nama daftar",
            dialogTitle = if (freshList == null) "Tambah daftar tugas" else "Edit daftar tugas",
            initialTitle = freshList?.title.orEmpty(),
            photoName = freshList?.coverPhotoPath,
            onPhotoBytes = freshList?.let { list ->
                { bytes -> viewModel.attachListCover(list, bytes) }
            },
            onPhotoRemoved = freshList?.let { list ->
                { viewModel.removeListCover(list) }
            },
            onSave = { title, pendingBytes ->
                if (freshList == null) {
                    viewModel.addList(title, pendingBytes)
                } else {
                    viewModel.editList(freshList, title)
                }
                listEditorTarget = null
            },
            onDelete = freshList?.let { list ->
                {
                    viewModel.deleteList(list)
                    listEditorTarget = null
                }
            },
            onDismiss = { listEditorTarget = null },
        )
    }

    taskEditorTarget?.let { target ->
        val freshTask = (target as? TodoTaskEditorTarget.Edit)?.let { edit ->
            tasksState.tasks.firstOrNull { it.id == edit.task.id } ?: edit.task
        }
        TodoEntryEditorDialog(
            titleLabel = "Nama tugas",
            dialogTitle = if (freshTask == null) "Tambah tugas" else "Edit tugas",
            initialTitle = freshTask?.title.orEmpty(),
            photoName = freshTask?.photoPath,
            onPhotoBytes = freshTask?.let { task ->
                { bytes -> viewModel.attachTaskPhoto(task, bytes) }
            },
            onPhotoRemoved = freshTask?.let { task ->
                { viewModel.removeTaskPhoto(task) }
            },
            onSave = { title, pendingBytes ->
                if (freshTask == null) {
                    viewModel.addTask(title, pendingBytes)
                } else {
                    viewModel.editTask(freshTask, title)
                }
                taskEditorTarget = null
            },
            onDelete = freshTask?.let { task ->
                {
                    viewModel.deleteTask(task)
                    taskEditorTarget = null
                }
            },
            onDismiss = { taskEditorTarget = null },
        )
    }
}

/**
 * Editor judul+foto untuk daftar maupun tugas. Mode tambah menahan bytes foto
 * secara lokal sampai disimpan (entitas belum ada); mode edit langsung memasang
 * lewat callback karena entitas sudah ada di DB.
 */
@Composable
private fun TodoEntryEditorDialog(
    titleLabel: String,
    dialogTitle: String,
    initialTitle: String,
    photoName: String?,
    onPhotoBytes: ((ByteArray) -> Unit)?,
    onPhotoRemoved: (() -> Unit)?,
    onSave: (String, ByteArray?) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val isEdit = onPhotoBytes != null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(dialogTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(titleLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                val editPhotoFile = if (isEdit) rememberPhotoFile(photoName) else null
                PhotoPickerSection(
                    photoModel = if (isEdit) editPhotoFile else pendingBytes,
                    onPhotoBytes = { bytes ->
                        if (isEdit && onPhotoBytes != null) {
                            onPhotoBytes(bytes)
                        } else {
                            pendingBytes = bytes
                        }
                    },
                    onPhotoRemoved = {
                        if (isEdit && onPhotoRemoved != null) {
                            onPhotoRemoved()
                        } else {
                            pendingBytes = null
                        }
                    },
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = collapseWhitespace(title)
                    if (clean.isEmpty()) {
                        error = "Nama tidak boleh kosong."
                        return@TextButton
                    }
                    onSave(clean, pendingBytes)
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Hapus", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        },
    )
}

@Composable
private fun TodoListCards(
    lists: List<TodoListSummary>,
    onOpen: (TodoListSummary) -> Unit,
    onEdit: (TodoListSummary) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items = lists, key = { it.list.id }) { summary ->
            val cover = rememberPhotoFile(summary.list.coverPhotoPath)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        role = Role.Button,
                        onClick = { onOpen(summary) },
                        onLongClick = { onEdit(summary) },
                    ),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (cover != null) {
                        PhotoThumbnailWithViewer(
                            photoModel = cover,
                            size = 44.dp,
                            contentDescription = "Cover ${summary.list.title}",
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = summary.list.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (summary.totalCount == 0) {
                                "Belum ada tugas"
                            } else {
                                "${summary.doneCount} dari ${summary.totalCount} selesai"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoTaskRows(
    tasks: List<TodoTaskEntity>,
    onDoneChanged: (TodoTaskEntity, Boolean) -> Unit,
    onDelete: (TodoTaskEntity) -> Unit,
    onEdit: (TodoTaskEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(items = tasks, key = { it.id }) { task ->
            ChecklistRow(
                title = task.title,
                checked = task.isDone,
                photoName = task.photoPath,
                onCheckedChanged = { done -> onDoneChanged(task, done) },
                onDelete = { onDelete(task) },
                onEdit = { onEdit(task) },
            )
        }
    }
}

@Composable
private fun EmptyTodoLists() {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconHeaderCircle(imageVector = AppIcons.Basket)
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Belum ada daftar tugas",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Bikin daftar baru lewat tombol tambah, atau bilang \"tambah daftar kerjaan\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyTodoTasks() {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Daftar ini masih kosong",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tambah tugas lewat tombol tambah atau perintah suara.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
