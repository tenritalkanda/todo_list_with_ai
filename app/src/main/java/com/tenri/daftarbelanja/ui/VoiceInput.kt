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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

@Composable
fun VoiceInputButton(
    enabled: Boolean,
    isProcessing: Boolean,
    startVoiceSignal: Int = 0,
    onVoiceStartConsumed: () -> Unit = {},
    onTranscript: (String, Long, String) -> Unit,
    onCaptureStateChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val currentOnTranscript by rememberUpdatedState(onTranscript)
    val currentOnCaptureStateChanged by rememberUpdatedState(onCaptureStateChanged)
    val currentOnVoiceStartConsumed by rememberUpdatedState(onVoiceStartConsumed)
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
        if (isCapturing) return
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

    LaunchedEffect(startVoiceSignal) {
        if (startVoiceSignal <= 0) return@LaunchedEffect
        currentOnVoiceStartConsumed()
        if (isCapturing || isProcessing) return@LaunchedEffect
        if (hasAudioPermission(context)) {
            startCapture()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isCapturing) currentOnCaptureStateChanged(false)
            androidCapture.release()
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "voice-press",
    )
    val buttonEnabled = !isProcessing && (enabled || isCapturing)
    val containerColor = when {
        !buttonEnabled -> MaterialTheme.colorScheme.surfaceVariant
        isCapturing -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val contentColor = when {
        !buttonEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        isCapturing -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onPrimary
    }

    Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        if (isCapturing) {
            val transition = rememberInfiniteTransition(label = "voice-pulse")
            val ringScale by transition.animateFloat(
                initialValue = 1f,
                targetValue = 1.12f,
                animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Restart),
                label = "voice-ring-scale",
            )
            val ringAlpha by transition.animateFloat(
                initialValue = 0.5f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Restart),
                label = "voice-ring-alpha",
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = ringScale
                        scaleY = ringScale
                        alpha = ringAlpha
                    }
                    .border(2.dp, MaterialTheme.colorScheme.secondary, CircleShape),
            )
        }
        Box(
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .background(containerColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = contentColor),
                    enabled = buttonEnabled,
                    role = Role.Button,
                    onClick = {
                        if (isCapturing) {
                            stopCapture()
                        } else if (hasAudioPermission(context)) {
                            startCapture()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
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
                    tint = contentColor,
                    modifier = Modifier.size(22.dp),
                )

                else -> Icon(
                    imageVector = AppIcons.Mic,
                    contentDescription = "Mulai perintah suara",
                    tint = contentColor,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

private fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * Wrapper tipis SpeechRecognizer bawaan Android. Wajib di-release saat
 * composable hilang supaya mikrofon tidak bocor.
 */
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
                                // Latency dihitung dari akhir ucapan; kalau callback
                                // onEndOfSpeech tidak pernah datang, pakai awal rekam.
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
