package com.tenri.daftarbelanja.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAB_SHOPPING = 0
private const val TAB_TODO = 1
private const val TAB_MAPS = 2

/**
 * Layar utama aplikasi. File ini hanya wiring: menyusun header, tab, dialog,
 * dan event ke ViewModel — tampilan per bagian ada di file masing-masing.
 */
@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel,
    todoViewModel: TodoViewModel,
    voiceShoppingSignal: Int = 0,
    openMapsSignal: Int = 0,
    askAnythingSignal: Int = 0,
    onWidgetSignalConsumed: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val apiKeyConfigured by viewModel.apiKeyConfigured.collectAsStateWithLifecycle()
    val apiKeyHint by viewModel.apiKeyHint.collectAsStateWithLifecycle()
    val apiKeyError by viewModel.apiKeyError.collectAsStateWithLifecycle()
    val commandState by viewModel.commandState.collectAsStateWithLifecycle()
    val aiDebugExchange by viewModel.aiDebugExchange.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val receiptHistory by viewModel.receiptHistory.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_SHOPPING) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showReceiptHistory by rememberSaveable { mutableStateOf(false) }
    var isVoiceCapturing by remember { mutableStateOf(false) }
    var todoAddSignal by remember { mutableIntStateOf(0) }
    var editorTarget by remember { mutableStateOf<ItemEditorTarget?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val commandFieldState = rememberTextFieldState()
    val receiptImageLaunchers = rememberReceiptImageLaunchers { image ->
        viewModel.scanReceipt(image.bytes, image.mimeType)
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val opened = withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)
            }
            if (opened == null) {
                viewModel.setBackupMessage("Gagal menulis file backup.")
            } else {
                opened.use { viewModel.exportBackupZip(it) }
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingRestoreUri = uri
    }

    val pendingItems = remember(state.items) { state.items.filterNot { it.isBought } }
    val boughtItems = remember(state.items) { state.items.filter { it.isBought } }
    val inputEnabled = apiKeyConfigured && !commandState.isProcessing && !isVoiceCapturing

    LaunchedEffect(voiceShoppingSignal, askAnythingSignal) {
        if (voiceShoppingSignal > 0 || askAnythingSignal > 0) selectedTab = TAB_SHOPPING
    }

    LaunchedEffect(openMapsSignal) {
        if (openMapsSignal > 0) {
            selectedTab = TAB_MAPS
            onWidgetSignalConsumed()
        }
    }

    // URL Maps dibuka lewat LaunchedEffect supaya hanya terbuka sekali
    // per permintaan — consumeMapsRequest membersihkan state setelahnya.
    LaunchedEffect(commandState.mapsUrl) {
        val url = commandState.mapsUrl ?: return@LaunchedEffect
        viewModel.consumeMapsRequest()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
            .onFailure {
                Toast.makeText(context, "Google Maps tidak bisa dibuka.", Toast.LENGTH_SHORT).show()
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            tab = selectedTab,
            themeMode = themeMode,
            onThemeModeSelected = viewModel::setThemeMode,
            onAddItem = {
                if (selectedTab == TAB_TODO) {
                    todoAddSignal += 1
                } else {
                    editorTarget = ItemEditorTarget.Add
                }
            },
            onOpenSettings = { showSettings = true },
            modifier = Modifier.statusBarsPadding(),
        )

        SecondaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == TAB_SHOPPING,
                onClick = { selectedTab = TAB_SHOPPING },
                text = { Text("Daftar Belanja") },
            )
            Tab(
                selected = selectedTab == TAB_TODO,
                onClick = { selectedTab = TAB_TODO },
                text = { Text("Tugas") },
            )
            Tab(
                selected = selectedTab == TAB_MAPS,
                onClick = { selectedTab = TAB_MAPS },
                text = { Text("Cari di Maps") },
            )
        }

        when (selectedTab) {
            TAB_TODO -> TodoTab(
                viewModel = todoViewModel,
                addSignal = todoAddSignal,
                voiceStartSignal = voiceShoppingSignal,
                focusSignal = askAnythingSignal,
                onSignalConsumed = onWidgetSignalConsumed,
                isVoiceCapturing = isVoiceCapturing,
                onVoiceCaptureChanged = { isVoiceCapturing = it },
                modifier = Modifier.weight(1f),
            )

            TAB_MAPS -> MapsCommandTab(
                enabled = !commandState.isProcessing && !isVoiceCapturing,
                isProcessing = commandState.isProcessing,
                message = commandState.message,
                isClarification = commandState.isClarification,
                onDismissFeedback = viewModel::dismissCommandMessage,
                onCommand = viewModel::processMapsCommand,
                onCaptureStateChanged = { isVoiceCapturing = it },
                modifier = Modifier.weight(1f),
            )

            else -> Column(modifier = Modifier.weight(1f)) {
                if (!apiKeyConfigured) {
                    ApiKeyCard(onClick = { showSettings = true })
                }

                Box(modifier = Modifier.weight(1f)) {
                    when {
                        state.isLoading -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }

                        state.items.isEmpty() -> EmptyShoppingList(
                            suggestionsEnabled = apiKeyConfigured,
                            onSuggestionSelected = { suggestion ->
                                commandFieldState.edit { replace(0, length, suggestion) }
                            },
                        )

                        else -> ShoppingItems(
                            pendingItems = pendingItems,
                            boughtItems = boughtItems,
                            onBoughtChanged = viewModel::setBought,
                            onDeleteItem = viewModel::deleteItem,
                            onEditItem = { editorTarget = ItemEditorTarget.Edit(it) },
                        )
                    }
                }

                CommandDock(
                    commandState = commandState,
                    apiKeyConfigured = apiKeyConfigured,
                    isVoiceCapturing = isVoiceCapturing,
                    enabled = inputEnabled,
                    fieldState = commandFieldState,
                    voiceStartSignal = voiceShoppingSignal,
                    focusSignal = askAnythingSignal,
                    onSignalConsumed = onWidgetSignalConsumed,
                    onSubmit = { viewModel.processTextCommand(it) },
                    onDismissFeedback = viewModel::dismissCommandMessage,
                    onVoiceCaptureChanged = { isVoiceCapturing = it },
                    onOpenCameraScan = receiptImageLaunchers.openCamera,
                    onOpenGalleryScan = receiptImageLaunchers.openGallery,
                    onOpenReceiptHistory = { showReceiptHistory = true },
                    onTranscript = { transcript, sttLatencyMs, engineLabel ->
                        viewModel.processTextCommand(transcript, sttLatencyMs, engineLabel)
                    },
                )
            }
        }
    }

    if (showReceiptHistory) {
        ReceiptHistoryDialog(
            receipts = receiptHistory,
            onDismiss = { showReceiptHistory = false },
        )
    }

    editorTarget?.let { target ->
        // Entity hasil snapshot bisa basi setelah foto diganti — ambil ulang
        // dari state supaya lampiran berikutnya tidak membocorkan file lama.
        val freshItem = (target as? ItemEditorTarget.Edit)?.let { edit ->
            state.items.firstOrNull { it.id == edit.item.id } ?: edit.item
        }
        ItemEditorDialog(
            target = target,
            items = state.items,
            onSave = { name, quantity, unit ->
                when (target) {
                    ItemEditorTarget.Add -> viewModel.addItem(name, quantity, unit)
                    is ItemEditorTarget.Edit -> viewModel.editItem(target.item, name, quantity, unit)
                }
                editorTarget = null
            },
            onEditExisting = { editorTarget = ItemEditorTarget.Edit(it) },
            onDismiss = { editorTarget = null },
            photoName = freshItem?.photoPath,
            onPhotoBytes = freshItem?.let { item ->
                { bytes -> viewModel.attachItemPhoto(item, bytes) }
            },
            onPhotoRemoved = freshItem?.let { item ->
                { viewModel.removeItemPhoto(item) }
            },
        )
    }

    if (showSettings) {
        SettingsDialog(
            apiKeyHint = apiKeyHint,
            apiKeyError = apiKeyError,
            apiKeyConfigured = apiKeyConfigured,
            aiDebugExchange = aiDebugExchange,
            backupMessage = backupState.message,
            backupInProgress = backupState.inProgress,
            onBackup = { backupLauncher.launch("daftar-belanja-${LocalDate.now()}.zip") },
            onRestore = {
                restoreLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "application/octet-stream"))
            },
            onSave = viewModel::saveApiKey,
            onClear = viewModel::clearApiKey,
            onDismiss = { showSettings = false },
        )
    }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restore dari backup?") },
            text = {
                Text(
                    "Semua daftar belanja, riwayat struk, dan daftar tugas saat ini akan diganti dengan isi file backup. Tema dan API key ikut dipulihkan. Tindakan ini tidak bisa dibatalkan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        scope.launch {
                            val opened = withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)
                            }
                            if (opened == null) {
                                viewModel.setBackupMessage("Gagal membaca file backup.")
                            } else {
                                opened.use { viewModel.restoreBackup(it) }
                            }
                        }
                    },
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun ScreenHeader(
    tab: Int,
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onAddItem: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isShoppingTab = tab == TAB_SHOPPING
    val isTodoTab = tab == TAB_TODO
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    isShoppingTab -> "Daftar Belanja"
                    isTodoTab -> "Tugas"
                    else -> "Cari di Maps"
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (isShoppingTab || isTodoTab) {
                FilledTonalIconButton(
                    onClick = onAddItem,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = if (isTodoTab) "Tambah tugas" else "Tambah barang",
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            ThemeModeButton(themeMode = themeMode, onThemeModeSelected = onThemeModeSelected)
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Pengaturan",
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemeModeButton(
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Icon(
                imageVector = when (themeMode) {
                    ThemeMode.SYSTEM -> AppIcons.ThemeAuto
                    ThemeMode.LIGHT -> AppIcons.ThemeLight
                    ThemeMode.DARK -> AppIcons.ThemeDark
                },
                contentDescription = "Pilih tema",
                modifier = Modifier.size(22.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ThemeMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label()) },
                    trailingIcon = {
                        if (mode == themeMode) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        onThemeModeSelected(mode)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "Ikut sistem"
    ThemeMode.LIGHT -> "Terang"
    ThemeMode.DARK -> "Gelap"
}

@Composable
private fun ApiKeyCard(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "API key belum diatur",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Atur key Coding Portal agar perintah suara bisa diproses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            TextButton(onClick = onClick) {
                Text("Atur")
            }
        }
    }
}
