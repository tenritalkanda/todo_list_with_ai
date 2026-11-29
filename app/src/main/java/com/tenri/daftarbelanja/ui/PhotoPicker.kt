package com.tenri.daftarbelanja.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Foto referensi disimpan lebih kecil dari struk — cukup buat thumbnail dan
// layar HP, bukan buat dibaca AI.
internal const val PHOTO_MAX_DIMENSION = 1024
internal const val PHOTO_JPEG_QUALITY = 82

class PhotoLaunchers(
    val openCamera: () -> Unit,
    val openGallery: () -> Unit,
)

/**
 * Picker kamera+galeri generik. Tiap fitur mengisi cacheDir-nya sendiri supaya
 * file temporer tidak tercampur, dan parameter kompresi bisa beda per use case
 * (struk butuh resolusi lebih besar untuk OCR AI).
 */
@Composable
fun rememberPhotoLaunchers(
    cacheDirName: String,
    maxDimension: Int,
    jpegQuality: Int,
    failureMessage: String,
    onImageReady: (ReceiptImageData) -> Unit,
): PhotoLaunchers {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnImageReady by rememberUpdatedState(onImageReady)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun processImage(uri: Uri, cacheFile: File?) {
        scope.launch {
            val image = runCatching {
                withContext(Dispatchers.IO) {
                    readReceiptImage(context.contentResolver, uri, maxDimension, jpegQuality)
                }
            }
            cacheFile?.delete()
            image.fold(
                onSuccess = { currentOnImageReady(it) },
                onFailure = {
                    Toast.makeText(context, failureMessage, Toast.LENGTH_SHORT).show()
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

    return PhotoLaunchers(
        openCamera = {
            runCatching {
                val directory = File(context.cacheDir, cacheDirName).apply { mkdirs() }
                val file = File.createTempFile("photo-", ".jpg", directory)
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

/** File foto tersimpan di filesDir/photos/ — nama file saja yang masuk DB. */
@Composable
internal fun rememberPhotoFile(photoName: String?): File? {
    val context = LocalContext.current
    return remember(photoName) {
        photoName?.let { File(File(context.filesDir, "photos"), it) }?.takeIf { it.exists() }
    }
}

/**
 * Thumbnail foto yang bisa di-tap untuk membuka viewer full-screen. Satu
 * implementasi untuk semua tempat (row belanja, kartu daftar, row tugas,
 * editor) supaya ukuran, bentuk, dan behavior viewer konsisten.
 */
@Composable
internal fun PhotoThumbnailWithViewer(
    photoModel: Any,
    size: androidx.compose.ui.unit.Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    var viewerOpen by remember { mutableStateOf(false) }
    AsyncImage(
        model = photoModel,
        contentDescription = contentDescription,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 4))
            .clickable { viewerOpen = true },
        contentScale = ContentScale.Crop,
    )
    if (viewerOpen) {
        PhotoViewerDialog(photoModel = photoModel, onDismiss = { viewerOpen = false })
    }
}

/**
 * Section foto di dalam dialog editor: thumbnail kalau sudah ada, tombol
 * kamera/galeri/hapus. Bytes hasil kompresi diserahkan ke parent lewat
 * [onPhotoBytes] — parent yang memutuskan simpan ke mana.
 */
@Composable
internal fun PhotoPickerSection(
    photoModel: Any?,
    onPhotoBytes: (ByteArray) -> Unit,
    onPhotoRemoved: () -> Unit,
) {
    var viewerOpen by remember { mutableStateOf(false) }
    val launchers = rememberPhotoLaunchers(
        cacheDirName = "photos-tmp",
        maxDimension = PHOTO_MAX_DIMENSION,
        jpegQuality = PHOTO_JPEG_QUALITY,
        failureMessage = "Foto tidak bisa dibaca.",
        onImageReady = { onPhotoBytes(it.bytes) },
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Foto",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (photoModel != null) {
                PhotoThumbnailWithViewer(
                    photoModel = photoModel,
                    size = 64.dp,
                    contentDescription = "Foto terlampir",
                )
            }
            TextButton(onClick = launchers.openCamera) { Text("Kamera") }
            TextButton(onClick = launchers.openGallery) { Text("Galeri") }
            if (photoModel != null) {
                TextButton(onClick = onPhotoRemoved) { Text("Hapus") }
            }
        }
    }
}

@Composable
internal fun PhotoViewerDialog(photoModel: Any, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.9f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = photoModel,
                    contentDescription = "Foto ukuran penuh",
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
