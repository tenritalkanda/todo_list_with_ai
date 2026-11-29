package com.tenri.daftarbelanja.data

import kotlinx.coroutines.flow.Flow

interface ReceiptRepository {
    fun observeReceiptsWithItems(): Flow<List<ReceiptWithItems>>

    suspend fun saveReceipt(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): ReceiptEntity
}

/** Validasi hasil scan AI sebelum masuk database — output AI tidak selalu benar. */
class RoomReceiptRepository(
    private val dao: ReceiptDao,
    private val now: () -> Long = System::currentTimeMillis,
) : ReceiptRepository {
    override fun observeReceiptsWithItems(): Flow<List<ReceiptWithItems>> = dao.observeReceiptsWithItems()

    override suspend fun saveReceipt(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): ReceiptEntity {
        require(items.isNotEmpty()) { "Struk tidak memiliki item" }
        require(items.all { it.name.isNotBlank() }) { "Nama item struk tidak boleh kosong" }
        require(items.all { (it.unitPrice ?: 0) >= 0 && (it.totalPrice ?: 0) >= 0 }) { "Harga item tidak valid" }
        return dao.insertReceiptWithItems(receipt.copy(createdAt = now()), items)
    }
}
