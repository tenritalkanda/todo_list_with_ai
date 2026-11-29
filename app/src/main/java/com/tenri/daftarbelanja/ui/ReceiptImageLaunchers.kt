package com.tenri.daftarbelanja.ui

import androidx.compose.runtime.Composable

class ReceiptImageLaunchers(
    val openCamera: () -> Unit,
    val openGallery: () -> Unit,
)

@Composable
fun rememberReceiptImageLaunchers(
    onImageReady: (ReceiptImageData) -> Unit,
): ReceiptImageLaunchers {
    val launchers = rememberPhotoLaunchers(
        cacheDirName = "receipts",
        maxDimension = 1600,
        jpegQuality = 86,
        failureMessage = "Foto struk tidak bisa dibaca.",
        onImageReady = onImageReady,
    )
    return ReceiptImageLaunchers(
        openCamera = launchers.openCamera,
        openGallery = launchers.openGallery,
    )
}
