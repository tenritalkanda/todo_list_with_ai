package com.tenri.daftarbelanja.data

import androidx.room3.Embedded
import androidx.room3.Relation

data class ReceiptWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["receiptId"])
    val items: List<ReceiptItemEntity>,
)
