package com.tenri.daftarbelanja.data

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL

@Database(
    entities = [ShoppingItemEntity::class, ReceiptEntity::class, ReceiptItemEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun backupDao(): BackupDao
}

// Tabel struk belum ada di v1, jadi migrasi ini membuatnya dari nol.
val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.executeSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `storeName` TEXT,
                `receiptDate` TEXT,
                `totalItems` INTEGER,
                `totalDiscount` INTEGER,
                `totalShopping` INTEGER,
                `cash` INTEGER,
                `change` INTEGER,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.executeSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipt_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `receiptId` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `quantity` REAL,
                `unit` TEXT,
                `unitPrice` INTEGER,
                `totalPrice` INTEGER,
                FOREIGN KEY(`receiptId`) REFERENCES `receipts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        connection.executeSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipt_items_receiptId` ON `receipt_items` (`receiptId`)",
        )
    }
}
