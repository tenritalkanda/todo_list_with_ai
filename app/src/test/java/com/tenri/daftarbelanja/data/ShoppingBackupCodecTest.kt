package com.tenri.daftarbelanja.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingBackupCodecTest {

    private fun sampleBackup() = ShoppingBackup(
        schemaVersion = ShoppingBackupCodec.SCHEMA_VERSION,
        exportedAt = 1_790_000_000_000L,
        apiKey = "ppe-sk-test-key-1234567890",
        themeMode = "dark",
        items = listOf(
            BackupItem(
                name = "Jeruk",
                quantity = 2.0,
                unit = "kg",
                isBought = true,
                createdAt = 1_000L,
                updatedAt = 2_000L,
            ),
            BackupItem(
                name = "Sabun Mandi",
                quantity = null,
                unit = null,
                isBought = false,
                createdAt = 3_000L,
                updatedAt = 3_000L,
            ),
        ),
        receipts = listOf(
            BackupReceipt(
                storeName = "Indomaret",
                receiptDate = "2026-11-29",
                totalItems = 2,
                totalDiscount = 1_000L,
                totalShopping = 25_000L,
                cash = 50_000L,
                change = 25_000L,
                createdAt = 4_000L,
                items = listOf(
                    BackupReceiptItem(
                        name = "Air Mineral",
                        quantity = 1.0,
                        unit = "botol",
                        unitPrice = 5_000L,
                        totalPrice = 5_000L,
                    ),
                    BackupReceiptItem(
                        name = "Roti",
                        quantity = 2.0,
                        unit = "pcs",
                        unitPrice = 10_000L,
                        totalPrice = 20_000L,
                    ),
                ),
            ),
        ),
    )

    @Test
    fun roundTripPreservesAllData() {
        val backup = sampleBackup()

        val decoded = ShoppingBackupCodec.decode(ShoppingBackupCodec.encode(backup))

        assertEquals(backup, decoded)
    }

    @Test
    fun decodeRejectsUnsupportedSchemaVersion() {
        val json = ShoppingBackupCodec.encode(sampleBackup().copy(schemaVersion = 99))

        val error = assertThrows(IllegalArgumentException::class.java) {
            ShoppingBackupCodec.decode(json)
        }

        assertTrue(error.message.orEmpty().contains("versi", ignoreCase = true))
    }

    @Test
    fun decodeRejectsBlankItemName() {
        val json = ShoppingBackupCodec.encode(
            sampleBackup().copy(items = listOf(sampleBackup().items.first().copy(name = "  "))),
        )

        val error = assertThrows(IllegalArgumentException::class.java) {
            ShoppingBackupCodec.decode(json)
        }

        assertTrue(error.message.orEmpty().contains("nama", ignoreCase = true))
    }

    @Test
    fun decodeRejectsNonPositiveQuantity() {
        val json = ShoppingBackupCodec.encode(
            sampleBackup().copy(items = listOf(sampleBackup().items.first().copy(quantity = 0.0))),
        )

        assertThrows(IllegalArgumentException::class.java) {
            ShoppingBackupCodec.decode(json)
        }
    }

    @Test
    fun decodeRejectsNegativeReceiptPrice() {
        val receipt = sampleBackup().receipts.first()
        val json = ShoppingBackupCodec.encode(
            sampleBackup().copy(
                receipts = listOf(
                    receipt.copy(items = listOf(receipt.items.first().copy(totalPrice = -1L))),
                ),
            ),
        )

        assertThrows(IllegalArgumentException::class.java) {
            ShoppingBackupCodec.decode(json)
        }
    }

    @Test
    fun decodeIgnoresUnknownKeysForForwardCompatibility() {
        val json = ShoppingBackupCodec.encode(sampleBackup())
            .replaceFirst("{", """{"futureField":true,""")

        val decoded = ShoppingBackupCodec.decode(json)

        assertEquals(sampleBackup(), decoded)
    }

    @Test
    fun decodeRejectsGarbageInput() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            ShoppingBackupCodec.decode("ini bukan json")
        }

        assertTrue(error.message.orEmpty().contains("backup", ignoreCase = true))
    }

    @Test
    fun backupItemMapsToEntityWithRecomputedNormalizedName() {
        val entity = BackupItem(
            name = "  Sabun   Mandi ",
            quantity = 1.0,
            unit = " pcs ",
            isBought = false,
            createdAt = 10L,
            updatedAt = 10L,
        ).toEntity()

        assertEquals("Sabun Mandi", entity.name)
        assertEquals(normalizeItemName("Sabun Mandi"), entity.normalizedName)
        assertEquals("pcs", entity.unit)
        assertEquals(0L, entity.id)
    }

    @Test
    fun entityRoundTripKeepsFieldsExceptIdAndNormalizedName() {
        val entity = ShoppingItemEntity(
            id = 42,
            name = "Kopi",
            normalizedName = "kopi",
            quantity = 3.0,
            unit = "sachet",
            isBought = true,
            createdAt = 100L,
            updatedAt = 200L,
        )

        val restored = entity.toBackupItem().toEntity()

        assertEquals(entity.copy(id = 0), restored)
        assertNull(restored.quantity.takeIf { it != 3.0 })
    }
}