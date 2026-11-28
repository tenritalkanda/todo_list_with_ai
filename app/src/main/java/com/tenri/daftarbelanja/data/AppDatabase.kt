package com.tenri.daftarbelanja.data

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [ShoppingItemEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shoppingItemDao(): ShoppingItemDao
}
