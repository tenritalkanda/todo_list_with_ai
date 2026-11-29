package com.tenri.daftarbelanja.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class ShoppingBackup(
    val schemaVersion: Int = ShoppingBackupCodec.SCHEMA_VERSION,
    val exportedAt: Long,
    val apiKey: String? = null,
    val themeMode: String? = null,
    val items: List<BackupItem> = emptyList(),
    val receipts: List<BackupReceipt> = emptyList(),
)

@Serializable
data class BackupItem(
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val isBought: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupReceipt(
    val storeName: String? = null,
    val receiptDate: String? = null,
    val totalItems: Int? = null,
    val totalDiscount: Long? = null,
    val totalShopping: Long? = null,
    val cash: Long? = null,
    val change: Long? = null,
    val createdAt: Long,
    val items: List<BackupReceiptItem> = emptyList(),
)

@Serializable
data class BackupReceiptItem(
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val unitPrice: Long? = null,
    val totalPrice: Long? = null,
)

/**
 * Encode/decode file backup JSON. Kalau format berubah incompatible, naikkan
 * SCHEMA_VERSION — restore menolak versi lain supaya data user tidak rusak.
 */
object ShoppingBackupCodec {
    const val SCHEMA_VERSION = 1

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: ShoppingBackup): String = json.encodeToString(ShoppingBackup.serializer(), backup)

    fun decode(raw: String): ShoppingBackup {
        val backup = try {
            json.decodeFromString(ShoppingBackup.serializer(), raw)
        } catch (error: SerializationException) {
            throw IllegalArgumentException("File bukan backup Daftar Belanja yang valid.")
        }
        validate(backup)
        return backup
    }

    private fun validate(backup: ShoppingBackup) {
        require(backup.schemaVersion == SCHEMA_VERSION) {
            "Versi file backup tidak didukung (v${backup.schemaVersion})."
        }
        require(backup.items.all { it.name.isNotBlank() }) {
            "File backup tidak valid: ada item tanpa nama."
        }
        require(backup.items.all { it.quantity == null || it.quantity > 0 }) {
            "File backup tidak valid: jumlah barang harus lebih dari nol."
        }
        require(backup.receipts.all { receipt -> receipt.items.all { it.name.isNotBlank() } }) {
            "File backup tidak valid: ada item struk tanpa nama."
        }
        require(
            backup.receipts.all { receipt ->
                receipt.items.all { (it.unitPrice ?: 0) >= 0 && (it.totalPrice ?: 0) >= 0 }
            },
        ) {
            "File backup tidak valid: harga item struk tidak boleh negatif."
        }
        require(backup.receipts.all { receipt -> receipt.items.all { it.quantity == null || it.quantity > 0 } }) {
            "File backup tidak valid: jumlah item struk harus lebih dari nol."
        }
    }
}

fun ShoppingItemEntity.toBackupItem(): BackupItem = BackupItem(
    name = name,
    quantity = quantity,
    unit = unit,
    isBought = isBought,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun BackupItem.toEntity(): ShoppingItemEntity {
    val cleanName = collapseWhitespace(name)
    return ShoppingItemEntity(
        name = cleanName,
        normalizedName = normalizeItemName(cleanName),
        quantity = quantity,
        unit = unit?.trim()?.lowercase()?.takeIf { it.isNotEmpty() },
        isBought = isBought,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

fun ReceiptWithItems.toBackupReceipt(): BackupReceipt = BackupReceipt(
    storeName = receipt.storeName,
    receiptDate = receipt.receiptDate,
    totalItems = receipt.totalItems,
    totalDiscount = receipt.totalDiscount,
    totalShopping = receipt.totalShopping,
    cash = receipt.cash,
    change = receipt.change,
    createdAt = receipt.createdAt,
    items = items.map { item ->
        BackupReceiptItem(
            name = item.name,
            quantity = item.quantity,
            unit = item.unit,
            unitPrice = item.unitPrice,
            totalPrice = item.totalPrice,
        )
    },
)

fun BackupReceipt.toEntities(): Pair<ReceiptEntity, List<ReceiptItemEntity>> {
    val receipt = ReceiptEntity(
        storeName = storeName,
        receiptDate = receiptDate,
        totalItems = totalItems,
        totalDiscount = totalDiscount,
        totalShopping = totalShopping,
        cash = cash,
        change = change,
        createdAt = createdAt,
    )
    val receiptItems = items.map { item ->
        ReceiptItemEntity(
            receiptId = 0,
            name = item.name,
            quantity = item.quantity,
            unit = item.unit,
            unitPrice = item.unitPrice,
            totalPrice = item.totalPrice,
        )
    }
    return receipt to receiptItems
}