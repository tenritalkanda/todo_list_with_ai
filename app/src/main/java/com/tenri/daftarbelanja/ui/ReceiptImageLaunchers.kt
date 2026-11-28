package com.tenri.daftarbelanja.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReceiptImageLaunchers(
    val openCamera: () -> Unit,
    val openGallery: () -> Unit,
)

@Composable
fun rememberReceiptImageLaunchers(
    onImageReady: (ReceiptImageData) -> Unit,
): ReceiptImageLaunchers {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnImageReady by rememberUpdatedState(onImageReady)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun processImage(uri: Uri, cacheFile: File?) {
        scope.launch {
            val image = runCatching {
                withContext(Dispatchers.IO) { readReceiptImage(context.contentResolver, uri) }
            }
            cacheFile?.delete()
            image.fold(
                onSuccess = { currentOnImageReady(it) },
                onFailure = {
                    Toast.makeText(context, "Foto struk tidak bisa dibaca.", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) processImage(uri, cacheFile = null)
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (success && uri != null) {
            processImage(uri, file)
        } else {
            file?.delete()
        }
    }

    return ReceiptImageLaunchers(
        openCamera = {
            runCatching {
                val directory = File(context.cacheDir, "receipts").apply { mkdirs() }
                val file = File.createTempFile("receipt-", ".jpg", directory)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                pendingCameraFile = file
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }.onFailure {
                pendingCameraFile?.delete()
                pendingCameraFile = null
                pendingCameraUri = null
                Toast.makeText(context, "Kamera tidak tersedia.", Toast.LENGTH_SHORT).show()
            }
        },
        openGallery = {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
    )
}
