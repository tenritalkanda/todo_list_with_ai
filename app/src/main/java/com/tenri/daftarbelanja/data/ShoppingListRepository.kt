package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow

/**
 * Satu-satunya pintu baca/tulis daftar belanja — validasi dipusatkan di sini
 * supaya semua jalur input (suara, manual, restore backup) lewat aturan yang sama.
 */
interface ShoppingListRepository {
    fun observeItems(): Flow<List<ShoppingItemEntity>>

    suspend fun getItems(): List<ShoppingItemEntity>

    suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity

    suspend fun updateItem(item: ShoppingItemEntity): Boolean

    suspend fun deleteItem(id: Long): Boolean
}

class RoomShoppingListRepository(
    private val dao: ShoppingItemDao,
    private val now: () -> Long = System::currentTimeMillis,
) : ShoppingListRepository {
    override fun observeItems(): Flow<List<ShoppingItemEntity>> = dao.observeItems()

    override suspend fun getItems(): List<ShoppingItemEntity> = dao.getItems()

    override suspend fun addItem(name: String, quantity: Double?, unit: String?): ShoppingItemEntity {
        val cleanName = cleanName(name)
        validateQuantity(quantity)
        val timestamp = now()
        val item = ShoppingItemEntity(
            name = cleanName,
            normalizedName = normalizeItemName(cleanName),
            quantity = quantity,
            unit = cleanUnit(unit),
            isBought = false,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        val id = dao.insert(item)
        return item.copy(id = id)
    }

    override suspend fun updateItem(item: ShoppingItemEntity): Boolean {
        val cleanName = cleanName(item.name)
        validateQuantity(item.quantity)
        val updated = item.copy(
            name = cleanName,
            normalizedName = normalizeItemName(cleanName),
            unit = cleanUnit(item.unit),
            updatedAt = now(),
        )
        return dao.update(updated) > 0
    }

    override suspend fun deleteItem(id: Long): Boolean = dao.deleteById(id) > 0

    private fun cleanName(name: String): String {
        val cleaned = collapseWhitespace(name)
        require(cleaned.isNotEmpty()) { "Nama barang tidak boleh kosong" }
        return cleaned
    }

    private fun validateQuantity(quantity: Double?) {
        require(quantity == null || quantity > 0) { "Jumlah barang harus lebih dari nol" }
    }

    private fun cleanUnit(unit: String?): String? =
        unit?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
}

fun collapseWhitespace(value: String): String =
    value.trim().replace(Regex("\\s+"), " ")

// Cek duplikat dan pencarian selalu pakai nama versi normalized,
// biar "Susu ", "susu", dan "SUSU" dianggap barang yang sama.
fun normalizeItemName(name: String): String =
    collapseWhitespace(name).lowercase()
