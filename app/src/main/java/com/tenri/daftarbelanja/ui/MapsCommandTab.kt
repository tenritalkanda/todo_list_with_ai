package com.tenri.daftarbelanja.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Tab pencarian Google Maps — input sama seperti tab belanja, tapi perintahnya diparse lokal. */
@Composable
internal fun MapsCommandTab(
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
            IconHeaderCircle(imageVector = Icons.Filled.Place)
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
            AnimatedCommandFeedback(
                message = message,
                isClarification = isClarification,
                onDismiss = onDismissFeedback,
            )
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
