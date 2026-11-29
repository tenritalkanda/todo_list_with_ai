package com.tenri.daftarbelanja.data

import androidx.room3.Embedded
import androidx.room3.Relation

data class TodoListWithTasks(
    @Embedded val list: TodoListEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["listId"])
    val tasks: List<TodoTaskEntity>,
)
