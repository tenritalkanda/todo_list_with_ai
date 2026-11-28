package com.tenri.daftarbelanja.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun VoiceInputButton(
    enabled: Boolean,
    isProcessing: Boolean,
    onTranscript: (String, Long, String) -> Unit,
    onCaptureStateChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val currentOnTranscript by rememberUpdatedState(onTranscript)
    val currentOnCaptureStateChanged by rememberUpdatedState(onCaptureStateChanged)
    var isCapturing by remember { mutableStateOf(false) }

    fun setCapturing(value: Boolean) {
        isCapturing = value
        currentOnCaptureStateChanged(value)
    }

    val androidCapture = remember {
        AndroidSpeechCapture(
            context = context,
            onResult = { transcript, latencyMs ->
                setCapturing(false)
                currentOnTranscript(transcript, latencyMs, "Android")
            },
            onError = { message ->
                setCapturing(false)
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        )
    }

    fun startCapture() {
        if (!hasAudioPermission(context)) return
        if (androidCapture.start()) {
            setCapturing(true)
        } else {
            Toast.makeText(context, "Speech recognizer Android tidak tersedia.", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopCapture() {
        androidCapture.stop()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startCapture()
        } else {
            setCapturing(false)
            Toast.makeText(context, "Izin mikrofon dibutuhkan.", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            androidCapture.release()
        }
    }

    FilledIconButton(
        onClick = {
            if (isCapturing) {
                stopCapture()
            } else if (hasAudioPermission(context)) {
                startCapture()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        enabled = !isProcessing && (enabled || isCapturing),
        modifier = Modifier.size(56.dp),
        shape = androidx.compose.foundation.shape.CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (isCapturing) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.primary
            },
            contentColor = if (isCapturing) {
                MaterialTheme.colorScheme.onSecondary
            } else {
                MaterialTheme.colorScheme.onPrimary
            },
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        ),
    ) {
        when {
            isProcessing -> CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                strokeWidth = 2.5.dp,
            )

            isCapturing -> Icon(
                imageVector = AppIcons.Stop,
                contentDescription = "Hentikan rekaman",
                modifier = Modifier.size(22.dp),
            )

            else -> Icon(
                imageVector = AppIcons.Mic,
                contentDescription = "Mulai perintah suara",
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

private class AndroidSpeechCapture(
    context: Context,
    private val onResult: (String, Long) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var startedAt = 0L
    private var speechEndedAt = 0L
    private val available = SpeechRecognizer.isRecognitionAvailable(context)

    init {
        if (available) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val transcript = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                        if (transcript.isNullOrBlank()) {
                            onError("Suara tidak terdengar jelas.")
                        } else {
                            onResult(
                                transcript,
                                System.currentTimeMillis() - speechEndedAt.takeIf { it > 0L }.orDefault(startedAt),
                            )
                        }
                    }

                    override fun onError(error: Int) {
                        onError("Speech recognizer gagal. Coba lagi.")
                    }

                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        speechEndedAt = System.currentTimeMillis()
                    }
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        }
    }

    fun start(): Boolean {
        val recognizer = recognizer ?: return false
        startedAt = System.currentTimeMillis()
        speechEndedAt = 0L
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer.startListening(intent)
        return true
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
    }
}

private fun Long?.orDefault(default: Long): Long = this ?: default
