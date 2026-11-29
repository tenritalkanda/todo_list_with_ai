package com.tenri.daftarbelanja.data

import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Penyimpanan file foto lokal. Entity database hanya menyimpan filename —
 * path absolut tidak portable antar device, padahal backup/restore melintasinya.
 */
interface PhotoStore {
    suspend fun save(bytes: ByteArray): String

    suspend fun read(name: String): ByteArray?

    suspend fun delete(name: String)

    suspend fun sweep(keepNames: Set<String>)

    fun file(name: String): File
}

class FilePhotoStore(private val dir: File) : PhotoStore {
    override suspend fun save(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val name = "photo-${UUID.randomUUID()}.jpg"
        File(dir, name).writeBytes(bytes)
        name
    }

    override suspend fun read(name: String): ByteArray? = withContext(Dispatchers.IO) {
        file(name).takeIf { it.isFile }?.readBytes()
    }

    override suspend fun delete(name: String) {
        withContext(Dispatchers.IO) { file(name).delete() }
    }

    // File yang tidak dirujuk row mana pun dibiarkan menumpuk diam-diam kalau
    // tidak disapu — dipanggil setelah restore dan cascade delete.
    override suspend fun sweep(keepNames: Set<String>) {
        withContext(Dispatchers.IO) {
            dir.listFiles()
                ?.filter { it.isFile && it.name !in keepNames }
                ?.forEach { it.delete() }
        }
    }

    override fun file(name: String): File = File(dir, name)

    companion object {
        const val DIR_NAME = "photos"
    }
}
