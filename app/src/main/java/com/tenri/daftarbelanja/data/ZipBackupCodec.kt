package com.tenri.daftarbelanja.data

import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Encode/decode backup ZIP: `backup.json` sebagai manifest (filename saja) +
 * foto sebagai entry biner `photos/<filename>`. Streaming dua arah — tidak ada
 * String raksasa atau inflasi base64 di heap.
 */
object ZipBackupCodec {
    const val MANIFEST_ENTRY = "backup.json"
    const val PHOTOS_PREFIX = "photos/"

    data class Decoded(
        val backup: ShoppingBackup,
        val photos: Map<String, ByteArray>,
    )

    fun encode(backup: ShoppingBackup, photos: Map<String, ByteArray>, output: OutputStream) {
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(ShoppingBackupCodec.encode(backup).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            photos.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry("$PHOTOS_PREFIX$name"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    fun decode(
        input: InputStream,
        maxEntries: Int = 2_000,
        maxTotalBytes: Long = 256L * 1024 * 1024,
    ): Decoded {
        var manifestBytes: ByteArray? = null
        val photos = mutableMapOf<String, ByteArray>()
        var totalBytes = 0L
        var entryCount = 0

        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                require(entryCount <= maxEntries) {
                    "File backup tidak valid: terlalu banyak entry."
                }
                validateEntryName(entry.name)
                // ZipInputStream.read mengembalikan -1 di akhir entry aktif,
                // jadi readBytes hanya membaca entry ini, bukan seluruh arsip.
                val bytes = zip.readBytes()
                totalBytes += bytes.size
                require(totalBytes <= maxTotalBytes) {
                    "File backup terlalu besar."
                }
                when {
                    entry.name == MANIFEST_ENTRY -> manifestBytes = bytes
                    entry.name.startsWith(PHOTOS_PREFIX) -> {
                        photos[entry.name.removePrefix(PHOTOS_PREFIX)] = bytes
                    }
                }
            }
        }

        val manifest = manifestBytes
            ?: throw IllegalArgumentException("File backup tidak valid: manifest tidak ditemukan.")
        val backup = ShoppingBackupCodec.decode(manifest.toString(Charsets.UTF_8))
        return Decoded(backup, photos)
    }

    // Arsip datang dari luar aplikasi — nama entry tidak pernah dipakai sebagai
    // path tulis, tapi tetap ditolak kalau mencoba traversal atau path absolut.
    private fun validateEntryName(name: String) {
        require(!name.contains("..") && !name.startsWith("/") && !name.contains("\\")) {
            "File backup tidak valid: nama entry mencurigakan."
        }
        require(name == MANIFEST_ENTRY || name.startsWith(PHOTOS_PREFIX)) {
            "File backup tidak valid: entry tidak dikenal."
        }
    }
}
