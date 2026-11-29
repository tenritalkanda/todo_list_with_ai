package com.tenri.daftarbelanja.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "todo_lists")
data class TodoListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val normalizedTitle: String,
    val coverPhotoPath: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
