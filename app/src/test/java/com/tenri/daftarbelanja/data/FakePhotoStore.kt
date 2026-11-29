package com.tenri.daftarbelanja.data

import java.io.File

/** Fake in-memory untuk test JVM — repo tidak punya mocking library. */
class FakePhotoStore : PhotoStore {
    val files = mutableMapOf<String, ByteArray>()
    private var nextName = 1

    override suspend fun save(bytes: ByteArray): String {
        val name = "photo-${nextName++}.jpg"
        files[name] = bytes
        return name
    }

    override suspend fun read(name: String): ByteArray? = files[name]

    override suspend fun delete(name: String) {
        files.remove(name)
    }

    override suspend fun sweep(keepNames: Set<String>) {
        files.keys.retainAll(keepNames)
    }

    override fun file(name: String): File = File(name)
}
