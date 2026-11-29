package com.tenri.daftarbelanja.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenri.daftarbelanja.data.ReceiptWithItems
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.normalizeItemName
import com.tenri.daftarbelanja.nlu.AiDebugExchange
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAB_SHOPPING = 0
private const val TAB_MAPS = 1
private const val MAX_BACKUP_CHARS = 10_000_000

@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel,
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
    var editorTarget by remember { mutableStateOf<ItemEditorTarget?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    val commandFieldState = rememberTextFieldState()
    val receiptImageLaunchers = rememberReceiptImageLaunchers { image ->
        viewModel.scanReceipt(image.bytes, image.mimeType)
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val json = viewModel.exportBackupJson() ?: return@launch
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream tidak tersedia")
                }
            }.fold(
                onSuccess = { "Backup tersimpan." },
                onFailure = { "Gagal menulis file backup." },
            )
            viewModel.setBackupMessage(message)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } ?: error("Input stream tidak tersedia")
                }
            }.getOrElse {
                viewModel.setBackupMessage("Gagal membaca file backup.")
                return@launch
            }
            if (text.length > MAX_BACKUP_CHARS) {
                viewModel.setBackupMessage("File backup terlalu besar.")
                return@launch
            }
            pendingRestoreJson = text
        }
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
            onAddItem = { editorTarget = ItemEditorTarget.Add },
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
                selected = selectedTab == TAB_MAPS,
                onClick = { selectedTab = TAB_MAPS },
                text = { Text("Cari di Maps") },
            )
        }

        when (selectedTab) {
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
            onBackup = { backupLauncher.launch("daftar-belanja-${LocalDate.now()}.json") },
            onRestore = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            },
            onSave = viewModel::saveApiKey,
            onClear = viewModel::clearApiKey,
            onDismiss = { showSettings = false },
        )
    }

    pendingRestoreJson?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Restore dari backup?") },
            text = {
                Text(
                    "Semua daftar belanja dan riwayat struk saat ini akan diganti dengan isi file backup. Tema dan API key ikut dipulihkan. Tindakan ini tidak bisa dibatalkan.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestoreJson = null
                        scope.launch { viewModel.restoreBackupJson(json) }
                    },
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) {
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isShoppingTab) "Daftar Belanja" else "Cari di Maps",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (isShoppingTab) {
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
                        contentDescription = "Tambah barang",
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
private fun ProgressCard(bought: Int, total: Int) {
    val progress by animateFloatAsState(
        targetValue = if (total == 0) 0f else bought.toFloat() / total,
        animationSpec = tween(durationMillis = 500),
        label = "shopping-progress",
    )
    val percent = if (total == 0) 0 else ((bought * 100f) / total).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bought == total) "Semua sudah dibeli" else "Sudah dibeli",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$bought dari $total item",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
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

@Composable
private fun EmptyShoppingList(
    suggestionsEnabled: Boolean,
    onSuggestionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Basket,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Daftar masih kosong",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (suggestionsEnabled) {
                "Ketuk mikrofon dan sebutkan barang yang perlu dibeli."
            } else {
                "Atur API key di atas untuk mulai menggunakan perintah suara."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (suggestionsEnabled) {
            Spacer(Modifier.height(24.dp))
            ExampleCommandChip(
                text = "Tambah jeruk 2 kg",
                onClick = { onSuggestionSelected("Tambah jeruk 2 kg") },
            )
            Spacer(Modifier.height(8.dp))
            ExampleCommandChip(
                text = "Hapus susu dari daftar",
                onClick = { onSuggestionSelected("Hapus susu dari daftar") },
            )
        }
    }
}

@Composable
private fun ExampleCommandChip(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = AppIcons.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ShoppingItems(
    pendingItems: List<ShoppingItemEntity>,
    boughtItems: List<ShoppingItemEntity>,
    onBoughtChanged: (ShoppingItemEntity, Boolean) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onEditItem: (ShoppingItemEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "progress") {
            ProgressCard(bought = boughtItems.size, total = pendingItems.size + boughtItems.size)
        }
        if (pendingItems.isNotEmpty()) {
            item(key = "pending-header") {
                SectionHeader(title = "Belum dibeli", count = pendingItems.size)
            }
            items(items = pendingItems, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    onBoughtChanged = { isBought -> onBoughtChanged(item, isBought) },
                    onDelete = { onDeleteItem(item) },
                    onEdit = { onEditItem(item) },
                )
            }
        }
        if (boughtItems.isNotEmpty()) {
            item(key = "bought-header") {
                SectionHeader(title = "Sudah dibeli", count = boughtItems.size)
            }
            items(items = boughtItems, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    onBoughtChanged = { isBought -> onBoughtChanged(item, isBought) },
                    onDelete = { onDeleteItem(item) },
                    onEdit = { onEditItem(item) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    onBoughtChanged: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val quantityText = formatItemQuantity(item.quantity, item.unit)
    val checked = item.isBought
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
        onDismiss = { onDelete() },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (checked) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .combinedClickable(
                        role = Role.Checkbox,
                        onClick = { onBoughtChanged(!checked) },
                        onLongClick = onEdit,
                    )
                    .semantics {
                        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                        customActions = listOf(
                            CustomAccessibilityAction("Edit ${item.name}") {
                                onEdit()
                                true
                            },
                            CustomAccessibilityAction("Hapus ${item.name}") {
                                onDelete()
                                true
                            },
                        )
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckIndicator(checked = checked)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (checked) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (checked) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (quantityText != null) {
                    Spacer(Modifier.width(12.dp))
                    QuantityPill(text = quantityText, muted = checked)
                }
            }
        }
    }
}

@Composable
private fun CheckIndicator(checked: Boolean) {
    val fillAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "check-fill",
    )
    val pop by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
        label = "check-pop",
    )
    val borderColor = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = fillAlpha))
            .border(BorderStroke(1.5.dp, borderColor), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = fillAlpha),
            modifier = Modifier.size(16.dp).scale(pop),
        )
    }
}

@Composable
private fun QuantityPill(text: String, muted: Boolean) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (muted) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private sealed interface ItemEditorTarget {
    data object Add : ItemEditorTarget
    data class Edit(val item: ShoppingItemEntity) : ItemEditorTarget
}

@Composable
private fun ItemEditorDialog(
    target: ItemEditorTarget,
    items: List<ShoppingItemEntity>,
    onSave: (String, Double?, String?) -> Unit,
    onEditExisting: (ShoppingItemEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialItem = (target as? ItemEditorTarget.Edit)?.item
    var name by remember(target) { mutableStateOf(initialItem?.name.orEmpty()) }
    var quantityText by remember(target) { mutableStateOf(formatQuantityInput(initialItem?.quantity)) }
    var unitText by remember(target) { mutableStateOf(initialItem?.unit.orEmpty()) }
    var error by remember(target) { mutableStateOf<String?>(null) }
    var duplicate by remember(target) { mutableStateOf<ShoppingItemEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialItem == null) "Tambah barang" else "Edit barang",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                        duplicate = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nama barang") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = quantityText,
                        onValueChange = {
                            quantityText = it
                            error = null
                            duplicate = null
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Jumlah") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                    TextField(
                        value = unitText,
                        onValueChange = {
                            unitText = it
                            error = null
                            duplicate = null
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Satuan") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                duplicate?.let { existing ->
                    TextButton(
                        onClick = { onEditExisting(existing) },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Edit ${existing.name}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanName = name.trim().replace(Regex("\\s+"), " ")
                    if (cleanName.isEmpty()) {
                        error = "Nama barang tidak boleh kosong."
                        return@TextButton
                    }
                    val quantity = parseQuantityInput(quantityText)
                    if (quantityText.isNotBlank() && (quantity == null || quantity <= 0)) {
                        error = "Jumlah harus angka lebih dari nol."
                        return@TextButton
                    }
                    val normalizedName = normalizeItemName(cleanName)
                    val duplicateItem = if (initialItem?.normalizedName != normalizedName) {
                        items.firstOrNull {
                            it.id != initialItem?.id &&
                                !it.isBought &&
                                it.normalizedName == normalizedName
                        }
                    } else {
                        null
                    }
                    if (duplicateItem != null) {
                        duplicate = duplicateItem
                        error = "$cleanName sudah ada di daftar."
                        return@TextButton
                    }
                    onSave(cleanName, quantity, unitText.trim().takeIf { it.isNotEmpty() })
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun CommandDock(
    commandState: CommandUiState,
    apiKeyConfigured: Boolean,
    isVoiceCapturing: Boolean,
    enabled: Boolean,
    fieldState: TextFieldState,
    voiceStartSignal: Int,
    focusSignal: Int,
    onSignalConsumed: () -> Unit,
    onSubmit: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onVoiceCaptureChanged: (Boolean) -> Unit,
    onOpenCameraScan: () -> Unit,
    onOpenGalleryScan: () -> Unit,
    onOpenReceiptHistory: () -> Unit,
    onTranscript: (String, Long, String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            ) {
                AnimatedVisibility(
                    visible = commandState.message != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    commandState.message?.let { message ->
                        CommandFeedback(
                            message = message,
                            isClarification = commandState.isClarification,
                            onDismiss = onDismissFeedback,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CommandField(
                        fieldState = fieldState,
                        enabled = enabled,
                        onSubmit = onSubmit,
                        modifier = Modifier.weight(1f),
                        focusSignal = focusSignal,
                        onFocusSignalConsumed = onSignalConsumed,
                    )
                    Spacer(Modifier.width(10.dp))
                    ReceiptScanButton(
                        enabled = !commandState.isProcessing && !isVoiceCapturing,
                        scanEnabled = enabled,
                        onOpenCamera = onOpenCameraScan,
                        onOpenGallery = onOpenGalleryScan,
                        onOpenHistory = onOpenReceiptHistory,
                    )
                    Spacer(Modifier.width(10.dp))
                    VoiceInputButton(
                        enabled = enabled,
                        isProcessing = commandState.isProcessing,
                        startVoiceSignal = voiceStartSignal,
                        onVoiceStartConsumed = onSignalConsumed,
                        onTranscript = onTranscript,
                        onCaptureStateChanged = onVoiceCaptureChanged,
                    )
                }
                val statusHint = when {
                    isVoiceCapturing -> "Merekam… ketuk tombol untuk berhenti"
                    commandState.isProcessing -> "Memproses perintah…"
                    !apiKeyConfigured -> "Atur API key untuk mulai menggunakan perintah suara"
                    else -> null
                }
                AnimatedVisibility(
                    visible = statusHint != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Text(
                        text = statusHint.orEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun MapsCommandTab(
    enabled: Boolean,
    isProcessing: Boolean,
    message: String?,
    isClarification: Boolean,
    onDismissFeedback: () -> Unit,
    onCommand: (String) -> Unit,
    onCaptureStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldState = rememberTextFieldState()

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Cari tempat atau rute",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ucapkan atau ketik perintah. Google Maps terbuka dengan rute lengkap warna kemacetan atau hasil terdekat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            ExampleCommandChip(
                text = "Arahkan ke Monas",
                onClick = { fieldState.edit { replace(0, length, "Arahkan ke Monas") } },
            )
            Spacer(Modifier.height(8.dp))
            ExampleCommandChip(
                text = "Cari spbu terdekat",
                onClick = { fieldState.edit { replace(0, length, "Cari spbu terdekat") } },
            )
            Spacer(Modifier.height(8.dp))
            ExampleCommandChip(
                text = "Cari apotek yang buka sekarang",
                onClick = { fieldState.edit { replace(0, length, "Cari apotek yang buka sekarang") } },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        ) {
            AnimatedVisibility(
                visible = message != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                message?.let {
                    CommandFeedback(
                        message = it,
                        isClarification = isClarification,
                        onDismiss = onDismissFeedback,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CommandField(
                    fieldState = fieldState,
                    enabled = enabled,
                    onSubmit = onCommand,
                    modifier = Modifier.weight(1f),
                    placeholder = "Arahkan ke… atau cari … terdekat",
                )
                Spacer(Modifier.width(10.dp))
                VoiceInputButton(
                    enabled = enabled,
                    isProcessing = isProcessing,
                    onTranscript = { transcript, _, _ -> onCommand(transcript) },
                    onCaptureStateChanged = onCaptureStateChanged,
                )
            }
        }
    }
}

@Composable
private fun ReceiptScanButton(
    enabled: Boolean,
    scanEnabled: Boolean,
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            ),
        ) {
            Icon(
                imageVector = AppIcons.Receipt,
                contentDescription = "Scan struk",
                modifier = Modifier.size(24.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Foto struk") },
                enabled = scanEnabled,
                onClick = {
                    expanded = false
                    onOpenCamera()
                },
            )
            DropdownMenuItem(
                text = { Text("Pilih dari galeri") },
                enabled = scanEnabled,
                onClick = {
                    expanded = false
                    onOpenGallery()
                },
            )
            DropdownMenuItem(
                text = { Text("History struk") },
                onClick = {
                    expanded = false
                    onOpenHistory()
                },
            )
        }
    }
}

@Composable
private fun CommandField(
    fieldState: TextFieldState,
    enabled: Boolean,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ketik perintah…",
    focusSignal: Int = 0,
    onFocusSignalConsumed: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusSignal) {
        if (focusSignal <= 0) return@LaunchedEffect
        focusRequester.requestFocus()
        keyboard?.show()
        onFocusSignalConsumed()
    }

    fun submit() {
        val command = fieldState.text.toString().trim()
        if (command.isEmpty()) return
        onSubmit(command)
        fieldState.edit { replace(0, length, "") }
    }

    TextField(
        state = fieldState,
        modifier = modifier.focusRequester(focusRequester),
        enabled = enabled,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        textStyle = MaterialTheme.typography.bodyLarge,
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        onKeyboardAction = { submit() },
        trailingIcon = {
            if (fieldState.text.isNotBlank() && enabled) {
                IconButton(onClick = ::submit) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim perintah",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = MaterialTheme.colorScheme.primary,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
private fun CommandFeedback(
    message: String,
    isClarification: Boolean,
    onDismiss: () -> Unit,
) {
    val containerColor = if (isClarification) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isClarification) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isClarification) Icons.Filled.Info else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = contentColor,
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup pesan",
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    apiKeyHint: String?,
    apiKeyError: String?,
    apiKeyConfigured: Boolean,
    aiDebugExchange: AiDebugExchange?,
    backupMessage: String?,
    backupInProgress: Boolean,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onSave: (String) -> Boolean,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val apiKeyState = rememberTextFieldState()
    val apiKeyText = apiKeyState.text.toString()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Pengaturan",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CODING PORTAL API KEY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (apiKeyHint != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Tersimpan: $apiKeyHint",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Text(
                        text = "Key disimpan terenkripsi di perangkat dan hanya dipakai untuk request Coding Portal dari HP ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SecureTextField(
                        state = apiKeyState,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (apiKeyConfigured) "Key baru" else "API key") },
                        placeholder = { Text("ppe-sk-...") },
                        shape = RoundedCornerShape(14.dp),
                    )
                    apiKeyError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (apiKeyConfigured) {
                        TextButton(
                            onClick = onClear,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text("Hapus key tersimpan")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CADANGAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Backup daftar belanja, riwayat struk, tema, dan API key ke satu file JSON. Pilih Google Drive sebagai lokasi supaya tersimpan di cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "File backup berisi API key — simpan di Drive pribadi dan jangan dibagikan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onBackup,
                            enabled = !backupInProgress,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Backup ke Drive")
                        }
                        OutlinedButton(
                            onClick = onRestore,
                            enabled = !backupInProgress,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Restore dari Drive")
                        }
                    }
                    backupMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DEBUG AI TERAKHIR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Hanya body JSON yang ditampilkan. Authorization header dan API key tidak ikut dicatat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (aiDebugExchange == null) {
                        Text(
                            text = "Belum ada request AI di session ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        DebugJsonBlock(title = "REQUEST JSON", rawText = aiDebugExchange.requestJson)
                        DebugJsonBlock(
                            title = "RESPONSE JSON",
                            rawText = aiDebugExchange.responseJson ?: "Belum ada response.",
                        )
                        aiDebugExchange.errorMessage?.let { error ->
                            Text(
                                text = "Error: $error",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (apiKeyText.isNotBlank() && onSave(apiKeyText)) onDismiss()
                },
                enabled = apiKeyText.isNotBlank(),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun DebugJsonBlock(title: String, rawText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            SelectionContainer {
                Text(
                    text = formatJsonForDisplay(rawText),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReceiptHistoryDialog(
    receipts: List<ReceiptWithItems>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "History Struk",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (receipts.isEmpty()) {
                    Text(
                        text = "Belum ada struk tersimpan. Scan struk dari tombol receipt di bawah.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    receipts.forEach { receiptWithItems ->
                        ReceiptHistoryCard(receiptWithItems)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun ReceiptHistoryCard(receiptWithItems: ReceiptWithItems) {
    val receipt = receiptWithItems.receipt
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = receipt.storeName ?: "Struk tanpa nama toko",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = receipt.receiptDate ?: "Tanggal tidak terbaca",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = formatRupiah(receipt.totalShopping),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "${receipt.totalItems ?: receiptWithItems.items.size} item",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            receiptWithItems.items.forEach { item ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val quantityText = formatItemQuantity(item.quantity, item.unit)
                        if (quantityText != null && item.unitPrice != null) {
                            Text(
                                text = "$quantityText × ${formatRupiah(item.unitPrice)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = formatRupiah(item.totalPrice ?: item.unitPrice),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            receipt.totalDiscount?.takeIf { it > 0 }?.let { discount ->
                Row {
                    Text(
                        text = "Diskon",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "- ${formatRupiah(discount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
