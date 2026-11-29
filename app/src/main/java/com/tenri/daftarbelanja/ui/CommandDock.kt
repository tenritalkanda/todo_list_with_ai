package com.tenri.daftarbelanja.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Panel input di bawah layar: kolom perintah teks, tombol scan struk,
 * dan tombol mikrofon, plus banner feedback hasil perintah terakhir.
 */
@Composable
internal fun CommandDock(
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
    onOpenCameraScan: (() -> Unit)? = null,
    onOpenGalleryScan: (() -> Unit)? = null,
    onOpenReceiptHistory: (() -> Unit)? = null,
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
                AnimatedCommandFeedback(
                    message = commandState.message,
                    isClarification = commandState.isClarification,
                    onDismiss = onDismissFeedback,
                )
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
                    if (onOpenCameraScan != null && onOpenGalleryScan != null && onOpenReceiptHistory != null) {
                        ReceiptScanButton(
                            enabled = !commandState.isProcessing && !isVoiceCapturing,
                            scanEnabled = enabled,
                            onOpenCamera = onOpenCameraScan,
                            onOpenGallery = onOpenGalleryScan,
                            onOpenHistory = onOpenReceiptHistory,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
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
internal fun CommandField(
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
