package com.tenri.daftarbelanja.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

private const val IDLE_SUBMIT_MS = 5_000L
private const val RESTART_DELAY_MS = 150L
private const val MAX_EMPTY_SEGMENTS = 3

@Composable
fun VoiceInputButton(
    enabled: Boolean,
    isProcessing: Boolean,
    startVoiceSignal: Int = 0,
    onVoiceStartConsumed: () -> Unit = {},
    onTranscript: (String, Long, String) -> Unit,
    onCaptureStateChanged: (Boolean) -> Unit,
    onLiveTextChanged: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val currentOnTranscript by rememberUpdatedState(onTranscript)
    val currentOnCaptureStateChanged by rememberUpdatedState(onCaptureStateChanged)
    val currentOnVoiceStartConsumed by rememberUpdatedState(onVoiceStartConsumed)
    val currentOnLiveTextChanged by rememberUpdatedState(onLiveTextChanged)
    var isCapturing by remember { mutableStateOf(false) }

    fun setCapturing(value: Boolean) {
        isCapturing = value
        currentOnCaptureStateChanged(value)
    }

    val androidCapture = remember {
        AndroidSpeechCapture(
            context = context,
            onLiveTextChanged = { committed, partial ->
                currentOnLiveTextChanged(committed, partial)
            },
            onFinished = { transcript, latencyMs ->
                setCapturing(false)
                if (transcript.isNotBlank()) {
                    currentOnTranscript(transcript, latencyMs, "Android")
                }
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

@Composable
fun VoiceTranscriptPanel(
    committed: String,
    partial: String,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ListeningPulse()
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Mendengarkan",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Spacer(Modifier.height(6.dp))
            if (committed.isBlank() && partial.isBlank()) {
                Text(
                    text = "Mulai ngomong…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 96.dp)
                        .verticalScroll(scrollState),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            append(committed)
                            if (partial.isNotBlank()) {
                                if (committed.isNotBlank()) append(" ")
                                withStyle(
                                    SpanStyle(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.55f),
                                    ),
                                ) {
                                    append(partial)
                                }
                            }
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                LaunchedEffect(committed, partial) {
                    scrollState.scrollTo(Int.MAX_VALUE)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Otomatis terkirim setelah diam 5 detik",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun ListeningPulse() {
    val transition = rememberInfiniteTransition(label = "voice-listen-pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "voice-listen-alpha",
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .graphicsLayer { alpha = pulseAlpha }
            .background(MaterialTheme.colorScheme.secondary, CircleShape),
    )
}

private fun hasAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

internal class VoiceTranscriptAccumulator {
    private val segments = mutableListOf<String>()
    private var live: String = ""

    fun onPartial(text: String) {
        live = text.trim()
    }

    fun onFinal(text: String) {
        val trimmed = text.trim()
        live = ""
        if (trimmed.isNotEmpty() && trimmed != segments.lastOrNull()) {
            segments += trimmed
        }
    }

    fun committed(): String = segments.joinToString(" ")

    fun partial(): String = live

    fun text(): String = when {
        segments.isEmpty() -> live
        live.isEmpty() -> committed()
        else -> "${committed()} $live"
    }

    fun reset() {
        segments.clear()
        live = ""
    }
}

private class AndroidSpeechCapture(
    context: Context,
    private val onLiveTextChanged: (String, String) -> Unit,
    private val onFinished: (String, Long) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val transcript = VoiceTranscriptAccumulator()
    private val available = SpeechRecognizer.isRecognitionAvailable(context)
    private var recognizer: SpeechRecognizer? = null
    private var capturing = false
    private var startedAt = 0L
    private var lastSpeechAt = 0L
    private var emptySegments = 0

    private val restartRunnable = Runnable {
        if (capturing) recognizer?.startListening(buildIntent())
    }
    private val idleSubmitRunnable = Runnable { endCapture() }

    init {
        if (available) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit

                    override fun onBeginningOfSpeech() {
                        if (!capturing) return
                        handler.removeCallbacks(idleSubmitRunnable)
                    }

                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        if (!capturing) return
                        lastSpeechAt = System.currentTimeMillis()
                        armIdleSubmit()
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (!capturing) return
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                        if (text.isNullOrBlank()) return
                        emptySegments = 0
                        lastSpeechAt = System.currentTimeMillis()
                        transcript.onPartial(text)
                        publishLiveText()
                        armIdleSubmit()
                    }

                    override fun onResults(results: Bundle?) {
                        if (!capturing) return
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                        if (text.isNullOrBlank()) {
                            onSegmentWithoutSpeech()
                        } else {
                            emptySegments = 0
                            transcript.onFinal(text)
                            publishLiveText()
                            armIdleSubmit()
                            restartListening()
                        }
                    }

                    override fun onError(error: Int) {
                        if (!capturing) return
                        when (error) {
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                            SpeechRecognizer.ERROR_NO_MATCH,
                            -> onSegmentWithoutSpeech()

                            else -> endCapture(
                                notify = if (transcript.text().isBlank()) {
                                    "Speech recognizer gagal. Coba lagi."
                                } else {
                                    null
                                },
                            )
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
        }
    }

    fun start(): Boolean {
        val recognizer = recognizer ?: return false
        transcript.reset()
        capturing = true
        startedAt = System.currentTimeMillis()
        lastSpeechAt = 0L
        emptySegments = 0
        onLiveTextChanged("", "")
        recognizer.startListening(buildIntent())
        return true
    }

    fun stop() {
        endCapture()
    }

    fun release() {
        val wasCapturing = capturing
        capturing = false
        handler.removeCallbacksAndMessages(null)
        if (wasCapturing) onLiveTextChanged("", "")
        recognizer?.destroy()
        recognizer = null
    }

    private fun onSegmentWithoutSpeech() {
        if (transcript.text().isNotBlank()) {
            armIdleSubmit()
            restartListening()
            return
        }
        emptySegments++
        if (emptySegments >= MAX_EMPTY_SEGMENTS) {
            endCapture(notify = "Suara tidak terdengar jelas.")
        } else {
            restartListening()
        }
    }

    private fun restartListening() {
        if (!capturing) return
        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, RESTART_DELAY_MS)
    }

    private fun armIdleSubmit() {
        if (!capturing) return
        handler.removeCallbacks(idleSubmitRunnable)
        val anchor = if (lastSpeechAt > 0L) lastSpeechAt else System.currentTimeMillis()
        val remaining = (anchor + IDLE_SUBMIT_MS - System.currentTimeMillis()).coerceAtLeast(0L)
        handler.postDelayed(idleSubmitRunnable, remaining)
    }

    private fun endCapture(notify: String? = null) {
        if (!capturing) return
        capturing = false
        handler.removeCallbacksAndMessages(null)
        val text = transcript.text()
        recognizer?.cancel()
        onLiveTextChanged("", "")
        if (text.isNotBlank()) {
            val since = if (lastSpeechAt > 0L) lastSpeechAt else startedAt
            onFinished(text, System.currentTimeMillis() - since)
        } else if (notify != null) {
            onError(notify)
        } else {
            onFinished("", 0L)
        }
    }

    private fun publishLiveText() {
        onLiveTextChanged(transcript.committed(), transcript.partial())
    }

    private fun buildIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    }
}