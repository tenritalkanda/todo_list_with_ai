package com.tenri.daftarbelanja.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val storeName: String?,
    val receiptDate: String?,
    val totalItems: Int?,
    val totalDiscount: Long?,
    val totalShopping: Long?,
    val cash: Long?,
    val change: Long?,
    val createdAt: Long,
)
