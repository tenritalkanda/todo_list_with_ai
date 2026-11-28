package com.tenri.daftarbelanja.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenri.daftarbelanja.data.ShoppingItemEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListScreen(viewModel: ShoppingListViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val apiKeyConfigured by viewModel.apiKeyConfigured.collectAsStateWithLifecycle()
    val apiKeyHint by viewModel.apiKeyHint.collectAsStateWithLifecycle()
    val apiKeyError by viewModel.apiKeyError.collectAsStateWithLifecycle()
    val commandState by viewModel.commandState.collectAsStateWithLifecycle()
    val sttBenchmark by viewModel.sttBenchmark.collectAsStateWithLifecycle()
    var showApiKeyDialog by rememberSaveable { mutableStateOf(false) }
    var sttEngine by rememberSaveable { mutableStateOf(SttEngineChoice.ANDROID) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daftar Belanja", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showApiKeyDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Pengaturan OpenAI API key",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (!apiKeyConfigured) {
                ApiKeyMissingBanner(onClick = { showApiKeyDialog = true })
            }
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.isLoading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }

                    state.items.isEmpty() -> EmptyShoppingList()

                    else -> ShoppingItems(
                        items = state.items,
                        onBoughtChanged = viewModel::setBought,
                    )
                }
            }
            CommandFeedback(commandState)
            SttEngineSelector(selected = sttEngine, onSelected = { sttEngine = it })
            SttBenchmarkSummary(sttBenchmark)
            CommandInputBar(
                enabled = apiKeyConfigured && !commandState.isProcessing,
                onSubmit = viewModel::processTextCommand,
                voiceInput = {
                    VoiceInputButton(
                        engine = sttEngine,
                        enabled = apiKeyConfigured,
                        transcribeCloud = viewModel::transcribeAudio,
                        onTranscript = { transcript, sttLatencyMs, engineLabel ->
                            viewModel.processTextCommand(transcript, sttLatencyMs, engineLabel)
                        },
                    )
                },
            )
        }
    }

    if (showApiKeyDialog) {
        ApiKeyDialog(
            apiKeyHint = apiKeyHint,
            apiKeyError = apiKeyError,
            apiKeyConfigured = apiKeyConfigured,
            onSave = viewModel::saveApiKey,
            onClear = viewModel::clearApiKey,
            onDismiss = { showApiKeyDialog = false },
        )
    }
}

@Composable
private fun ApiKeyMissingBanner(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.tertiary,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "OpenAI API key belum diatur",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = onClick,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
            ) {
                Text("Atur")
            }
        }
    }
}

@Composable
private fun ApiKeyDialog(
    apiKeyHint: String?,
    apiKeyError: String?,
    apiKeyConfigured: Boolean,
    onSave: (String) -> Boolean,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val apiKeyState = rememberTextFieldState()

    fun saveAndClose() {
        if (onSave(apiKeyState.text.toString())) {
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("OpenAI API Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (apiKeyHint != null) {
                    Text(
                        text = "Tersimpan: $apiKeyHint",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = "Key disimpan terenkripsi di perangkat dan hanya dipakai untuk request OpenAI dari HP ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecureTextField(
                    state = apiKeyState,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (apiKeyConfigured) "Key baru" else "API key") },
                    placeholder = { Text("sk-...") },
                )
                apiKeyError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::saveAndClose) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                if (apiKeyConfigured) {
                    TextButton(
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text("Hapus")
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
private fun CommandFeedback(state: CommandUiState) {
    val message = state.message ?: return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (state.isClarification) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.latencyMs != null) {
                val tokenText = state.totalTokens?.let { " • $it token" }.orEmpty()
                val sttText = state.sttLatencyMs?.let { " • STT ${state.sttEngine}: $it ms" }.orEmpty()
                Text(
                    text = "${state.latencyMs} ms$tokenText$sttText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SttBenchmarkSummary(benchmark: SttBenchmarkUiState) {
    val android = benchmark.androidMs?.let { "Android $it ms" } ?: "Android belum diuji"
    val openAi = benchmark.openAiMs?.let { "OpenAI $it ms" } ?: "OpenAI belum diuji"
    val winner = if (benchmark.androidMs != null && benchmark.openAiMs != null) {
        if (benchmark.androidMs <= benchmark.openAiMs) " • Android lebih cepat" else " • OpenAI lebih cepat"
    } else {
        ""
    }
    Text(
        text = "Benchmark STT: $android • $openAi$winner",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CommandInputBar(
    enabled: Boolean,
    onSubmit: (String) -> Unit,
    voiceInput: @Composable () -> Unit,
) {
    val commandState = rememberTextFieldState()

    fun submit() {
        val command = commandState.text.toString().trim()
        if (command.isEmpty()) return
        onSubmit(command)
        commandState.edit { replace(0, length, "") }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                state = commandState,
                modifier = Modifier.weight(1f),
                enabled = enabled,
                placeholder = { Text("Ketik perintah, mis. tambah jeruk 2 kg") },
            )
            Button(onClick = ::submit, enabled = enabled) {
                Text("Kirim")
            }
            voiceInput()
        }
    }
}

@Composable
private fun EmptyShoppingList(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Daftar masih kosong",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Barang yang kamu tambahkan akan muncul di sini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShoppingItems(
    items: List<ShoppingItemEntity>,
    onBoughtChanged: (ShoppingItemEntity, Boolean) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = items, key = { it.id }) { item ->
            ShoppingItemRow(
                item = item,
                onBoughtChanged = { isBought -> onBoughtChanged(item, isBought) },
            )
        }
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    onBoughtChanged: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = 64.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.isBought,
                onCheckedChange = onBoughtChanged,
                modifier = Modifier.semantics {
                    contentDescription = if (item.isBought) {
                        "Tandai ${item.name} belum dibeli"
                    } else {
                        "Tandai ${item.name} sudah dibeli"
                    }
                },
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isBought) TextDecoration.LineThrough else null,
                )
                formatItemQuantity(item.quantity, item.unit)?.let { quantityText ->
                    Text(
                        text = quantityText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
