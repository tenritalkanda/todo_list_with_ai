package com.tenri.daftarbelanja.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "shopping_items")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String,
    val quantity: Double?,
    val unit: String?,
    val isBought: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val photoPath: String? = null,
)
