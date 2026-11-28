package com.tenri.daftarbelanja

import android.app.Application
import androidx.room3.Room
import com.tenri.daftarbelanja.data.AppDatabase
import com.tenri.daftarbelanja.data.RoomShoppingListRepository
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.security.ApiKeyStore
import com.tenri.daftarbelanja.security.SecureApiKeyStore

class ShoppingApplication : Application() {
    lateinit var repository: ShoppingListRepository
        private set

    lateinit var apiKeyStore: ApiKeyStore
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "daftar-belanja.db",
        ).build()
        repository = RoomShoppingListRepository(database.shoppingItemDao())
        apiKeyStore = SecureApiKeyStore(this)
    }
}
