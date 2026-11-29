package com.tenri.daftarbelanja.data

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.async.executeSQL

@Database(
    entities = [
        ShoppingItemEntity::class,
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        TodoListEntity::class,
        TodoTaskEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun backupDao(): BackupDao
    abstract fun todoDao(): TodoDao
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

// v3: foto referensi untuk barang belanja + dua tabel baru untuk fitur tugas.
// DDL mengikuti persis definisi entity — Room memvalidasi skema hasil migrasi
// saat database dibuka, jadi nama kolom/tipe/nullability harus sama.
val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.executeSQL("ALTER TABLE `shopping_items` ADD COLUMN `photoPath` TEXT")
        connection.executeSQL(
            """
            CREATE TABLE IF NOT EXISTS `todo_lists` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `normalizedTitle` TEXT NOT NULL,
                `coverPhotoPath` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        connection.executeSQL(
            """
            CREATE TABLE IF NOT EXISTS `todo_tasks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `listId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `normalizedTitle` TEXT NOT NULL,
                `photoPath` TEXT,
                `isDone` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`listId`) REFERENCES `todo_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        connection.executeSQL(
            "CREATE INDEX IF NOT EXISTS `index_todo_tasks_listId` ON `todo_tasks` (`listId`)",
        )
    }
}
