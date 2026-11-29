package com.tenri.daftarbelanja.ui

import com.tenri.daftarbelanja.data.PhotoStore

/**
 * Lifecycle pasang/copot foto untuk semua entitas (barang, daftar, tugas).
 * Urutannya harus konsisten di semua pemakai: file baru disimpan dulu, persist
 * nama ke DB, baru file lama dihapus — kalau persist gagal, file baru dibuang
 * supaya tidak jadi orphan.
 */
internal suspend fun PhotoStore.attachPhoto(
    bytes: ByteArray,
    previousName: String?,
    persist: suspend (String) -> Boolean,
) {
    val name = save(bytes)
    if (persist(name)) {
        previousName?.let { delete(it) }
    } else {
        delete(name)
    }
}

internal suspend fun PhotoStore.detachPhoto(
    previousName: String?,
    persist: suspend () -> Boolean,
) {
    if (persist()) {
        previousName?.let { delete(it) }
    }
}
