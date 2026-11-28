package com.tenri.daftarbelanja.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.launch

enum class SttEngineChoice(val label: String) {
    ANDROID("Android"),
    OPENAI("OpenAI"),
}

@Composable
fun SttEngineSelector(
    selected: SttEngineChoice,
    onSelected: (SttEngineChoice) -> Unit,
) {
    androidx.compose.foundation.layout.Row {
        SttEngineChoice.entries.forEach { engine ->
            TextButton(
                onClick = { onSelected(engine) },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (engine == selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
            ) {
                Text(engine.label)
            }
        }
    }
}

@Composable
fun VoiceInputButton(
    engine: SttEngineChoice,
    enabled: Boolean,
    transcribeCloud: suspend (File) -> String,
    onTranscript: (String, Long, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnTranscript by rememberUpdatedState(onTranscript)
    val currentTranscribeCloud by rememberUpdatedState(transcribeCloud)
    var isCapturing by remember { mutableStateOf(false) }
    var audioCapture by remember { mutableStateOf<AudioCapture?>(null) }

    val androidCapture = remember {
        AndroidSpeechCapture(
            context = context,
            onResult = { transcript, latencyMs ->
                isCapturing = false
                currentOnTranscript(transcript, latencyMs, SttEngineChoice.ANDROID.label)
            },
            onError = { message ->
                isCapturing = false
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        )
    }

    fun startCapture() {
        if (!hasAudioPermission(context)) return
        if (engine == SttEngineChoice.ANDROID) {
            isCapturing = androidCapture.start()
            if (!isCapturing) Toast.makeText(context, "Speech recognizer Android tidak tersedia.", Toast.LENGTH_SHORT).show()
        } else {
            val capture = AudioCapture(context)
            if (capture.start()) {
                audioCapture = capture
                isCapturing = true
            } else {
                Toast.makeText(context, "Recorder tidak bisa dimulai.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun stopCapture() {
        if (engine == SttEngineChoice.ANDROID) {
            androidCapture.stop()
            return
        }
        val capture = audioCapture ?: return
        val audioFile = capture.stop()
        audioCapture = null
        isCapturing = false
        if (audioFile == null) {
            Toast.makeText(context, "Rekaman kosong.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val transcriptionStartedAt = System.currentTimeMillis()
            runCatching { currentTranscribeCloud(audioFile) }
                .onSuccess { transcript ->
                    currentOnTranscript(
                        transcript,
                        System.currentTimeMillis() - transcriptionStartedAt,
                        SttEngineChoice.OPENAI.label,
                    )
                }
                .onFailure {
                    Toast.makeText(context, "Transkripsi OpenAI gagal.", Toast.LENGTH_SHORT).show()
                }
            audioFile.delete()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startCapture() else Toast.makeText(context, "Izin mikrofon dibutuhkan.", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(Unit) {
        onDispose {
            androidCapture.release()
            audioCapture?.cancel()
        }
    }

    TextButton(
        onClick = {
            if (isCapturing) {
                stopCapture()
            } else if (hasAudioPermission(context)) {
                startCapture()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        enabled = enabled,
    ) {
        Text(if (isCapturing) "Stop" else "Mic")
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

private class AudioCapture(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    var startedAt = 0L
        private set

    fun start(): Boolean = runCatching {
        val file = File.createTempFile("voice-command-", ".m4a", context.cacheDir)
        val mediaRecorder = createRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(16_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        outputFile = file
        recorder = mediaRecorder
        startedAt = System.currentTimeMillis()
    }.isSuccess

    fun stop(): File? {
        val file = outputFile
        runCatching {
            recorder?.stop()
            recorder?.release()
        }
        recorder = null
        outputFile = null
        return file?.takeIf { it.length() > 0 }
    }

    fun cancel() {
        runCatching { recorder?.release() }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }

    @Suppress("DEPRECATION")
    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
}

private fun Long?.orDefault(default: Long): Long = this ?: default
