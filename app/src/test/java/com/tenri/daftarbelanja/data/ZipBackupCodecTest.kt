package com.tenri.daftarbelanja.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZipBackupCodecTest {
    private fun sampleBackup() = ShoppingBackup(
        exportedAt = 5_000L,
        themeMode = "dark",
        items = listOf(
            BackupItem(
                name = "Coklat",
                quantity = 1.0,
                unit = "pcs",
                isBought = false,
                createdAt = 10L,
                updatedAt = 11L,
                photoPath = "photo-coklat.jpg",
            ),
        ),
        todoLists = listOf(
            BackupTodoList(
                title = "Rumah Tangga",
                coverPhotoPath = "photo-cover.jpg",
                createdAt = 20L,
                updatedAt = 21L,
                tasks = listOf(
                    BackupTodoTask(
                        title = "Cuci piring",
                        photoPath = "photo-task.jpg",
                        isDone = true,
                        createdAt = 22L,
                        updatedAt = 23L,
                    ),
                ),
            ),
        ),
    )

    private fun samplePhotos() = mapOf(
        "photo-coklat.jpg" to byteArrayOf(1, 2, 3),
        "photo-cover.jpg" to byteArrayOf(4, 5, 6),
        "photo-task.jpg" to byteArrayOf(7, 8, 9),
    )

    @Test
    fun roundTripPreservesManifestAndPhotoBytes() {
        val output = ByteArrayOutputStream()
        ZipBackupCodec.encode(sampleBackup(), samplePhotos(), output)

        val decoded = ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray()))

        assertEquals("Coklat", decoded.backup.items.single().name)
        assertEquals("photo-coklat.jpg", decoded.backup.items.single().photoPath)
        assertEquals("Rumah Tangga", decoded.backup.todoLists.single().title)
        assertEquals("photo-cover.jpg", decoded.backup.todoLists.single().coverPhotoPath)
        assertEquals("Cuci piring", decoded.backup.todoLists.single().tasks.single().title)
        assertTrue(decoded.backup.todoLists.single().tasks.single().isDone)
        assertEquals(3, decoded.photos.size)
        assertArrayEquals(byteArrayOf(1, 2, 3), decoded.photos["photo-coklat.jpg"])
        assertArrayEquals(byteArrayOf(7, 8, 9), decoded.photos["photo-task.jpg"])
    }

    @Test
    fun decodeRejectsZipWithoutManifest() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("photos/photo-a.jpg"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }

        val result = runCatching { ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray())) }

        assertTrue(result.isFailure)
    }

    @Test
    fun decodeRejectsZipSlipEntryNames() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(ShoppingBackupCodec.encode(sampleBackup()).toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("../evil.jpg"))
            zip.write(byteArrayOf(1))
            zip.closeEntry()
        }

        val result = runCatching { ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray())) }

        assertTrue(result.isFailure)
    }

    @Test
    fun decodeRejectsArchiveExceedingEntryLimit() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(ShoppingBackupCodec.encode(sampleBackup()).toByteArray())
            zip.closeEntry()
            repeat(5) { index ->
                zip.putNextEntry(ZipEntry("photos/photo-$index.jpg"))
                zip.write(byteArrayOf(1))
                zip.closeEntry()
            }
        }

        val result = runCatching {
            ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray()), maxEntries = 3)
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun decodeRejectsArchiveExceedingUncompressedSizeLimit() {
        val output = ByteArrayOutputStream()
        ZipBackupCodec.encode(sampleBackup(), samplePhotos(), output)

        val result = runCatching {
            ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray()), maxTotalBytes = 10)
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun decodeRejectsManifestWithUnsupportedSchemaVersion() {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(ShoppingBackupCodec.encode(sampleBackup().copy(schemaVersion = 99)).toByteArray())
            zip.closeEntry()
        }

        val result = runCatching { ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray())) }

        assertTrue(result.isFailure)
    }

    @Test
    fun legacyV1JsonStillDecodesWithEmptyTodosAndNoPhotos() {
        val legacyJson = """
        {
            "schemaVersion": 1,
            "exportedAt": 1000,
            "items": [
                {
                    "name": "Jeruk",
                    "quantity": 2.0,
                    "unit": "kg",
                    "isBought": false,
                    "createdAt": 100,
                    "updatedAt": 100
                }
            ],
            "receipts": []
        }
        """.trimIndent()

        val backup = ShoppingBackupCodec.decode(legacyJson)

        assertEquals(1, backup.items.size)
        assertNull(backup.items.single().photoPath)
        assertTrue(backup.todoLists.isEmpty())
    }

    @Test
    fun manifestInsideZipUsesSchemaVersionTwo() {
        val output = ByteArrayOutputStream()
        ZipBackupCodec.encode(sampleBackup(), emptyMap(), output)

        val decoded = ZipBackupCodec.decode(ByteArrayInputStream(output.toByteArray()))

        assertEquals(2, decoded.backup.schemaVersion)
    }
}
