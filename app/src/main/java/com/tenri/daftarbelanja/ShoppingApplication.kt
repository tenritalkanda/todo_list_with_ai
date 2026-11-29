package com.tenri.daftarbelanja

import android.app.Application
import androidx.room3.Room
import com.tenri.daftarbelanja.data.AppDatabase
import com.tenri.daftarbelanja.data.BackupStore
import com.tenri.daftarbelanja.data.MIGRATION_1_2
import com.tenri.daftarbelanja.data.ReceiptRepository
import com.tenri.daftarbelanja.data.RoomBackupStore
import com.tenri.daftarbelanja.data.RoomReceiptRepository
import com.tenri.daftarbelanja.data.RoomShoppingListRepository
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.security.ApiKeyStore
import com.tenri.daftarbelanja.security.SecureApiKeyStore

class ShoppingApplication : Application() {
    lateinit var repository: ShoppingListRepository
        private set

    lateinit var apiKeyStore: ApiKeyStore
        private set

    lateinit var receiptRepository: ReceiptRepository
        private set

    lateinit var backupStore: BackupStore
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            "daftar-belanja.db",
        ).addMigrations(MIGRATION_1_2).build()
        repository = RoomShoppingListRepository(database.shoppingItemDao())
        receiptRepository = RoomReceiptRepository(database.receiptDao())
        backupStore = RoomBackupStore(database.backupDao())
        apiKeyStore = SecureApiKeyStore(this)
    }
}
