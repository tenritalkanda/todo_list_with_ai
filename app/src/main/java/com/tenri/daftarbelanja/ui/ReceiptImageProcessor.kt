package com.tenri.daftarbelanja.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

data class ReceiptImageData(
    val bytes: ByteArray,
    val mimeType: String = "image/jpeg",
)

/**
 * Membaca foto struk untuk dikirim ke AI: koreksi rotasi EXIF (orientasi sering
 * cuma metadata), lalu kecilkan ke 1600px — megapixel besar cuma membengkakkan upload.
 */
fun readReceiptImage(
    contentResolver: ContentResolver,
    uri: Uri,
    maxDimension: Int = RECEIPT_IMAGE_MAX_DIMENSION,
    jpegQuality: Int = RECEIPT_IMAGE_JPEG_QUALITY,
): ReceiptImageData {
    val orientation = contentResolver.openInputStream(uri)?.use { input ->
        runCatching {
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    val originalBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IOException("Gambar tidak bisa dibaca")

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Gambar tidak valid")

    var sampleSize = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maxDimension) {
        sampleSize *= 2
    }
    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = BitmapFactory.decodeByteArray(originalBytes, 0, originalBytes.size, decodeOptions)
        ?: throw IOException("Gambar tidak bisa didecode")
    val rotated = decoded.rotatedForExif(orientation)
    val scale = min(1f, maxDimension.toFloat() / max(rotated.width, rotated.height).toFloat())
    val outputBitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).toInt().coerceAtLeast(1),
            (rotated.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    } else {
        rotated
    }

    val output = ByteArrayOutputStream()
    outputBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, output)
    if (outputBitmap !== rotated) outputBitmap.recycle()
    if (rotated !== decoded) rotated.recycle()
    decoded.recycle()
    return ReceiptImageData(bytes = output.toByteArray())
}

private fun Bitmap.rotatedForExif(orientation: Int): Bitmap {
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return this
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(degrees) }, true)
}

private const val RECEIPT_IMAGE_MAX_DIMENSION = 1600
private const val RECEIPT_IMAGE_JPEG_QUALITY = 86
