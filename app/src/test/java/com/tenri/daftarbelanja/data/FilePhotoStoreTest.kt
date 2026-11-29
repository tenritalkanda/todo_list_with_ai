package com.tenri.daftarbelanja.data

import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FilePhotoStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveWritesBytesAndReadRoundTrips() = runTest {
        val store = FilePhotoStore(tempFolder.root)
        val bytes = byteArrayOf(1, 2, 3, 99)

        val name = store.save(bytes)

        assertTrue(store.file(name).isFile)
        assertArrayEquals(bytes, store.read(name))
    }

    @Test
    fun saveGeneratesUniqueNames() = runTest {
        val store = FilePhotoStore(tempFolder.root)

        val first = store.save(byteArrayOf(1))
        val second = store.save(byteArrayOf(2))

        assertNotEquals(first, second)
    }

    @Test
    fun readReturnsNullForMissingPhoto() = runTest {
        val store = FilePhotoStore(tempFolder.root)

        assertNull(store.read("tidak-ada.jpg"))
    }

    @Test
    fun deleteRemovesFile() = runTest {
        val store = FilePhotoStore(tempFolder.root)
        val name = store.save(byteArrayOf(1, 2, 3))

        store.delete(name)

        assertFalse(store.file(name).exists())
        assertNull(store.read(name))
    }

    @Test
    fun sweepRemovesEverythingExceptKeptNames() = runTest {
        val store = FilePhotoStore(tempFolder.root)
        val kept = store.save(byteArrayOf(1))
        val dropped = store.save(byteArrayOf(2))

        store.sweep(keepNames = setOf(kept))

        assertTrue(store.file(kept).exists())
        assertFalse(store.file(dropped).exists())
    }

    @Test
    fun fileResolvesInsidePhotoDirectory() = runTest {
        val dir = tempFolder.root
        val store = FilePhotoStore(dir)

        assertEquals(File(dir, "abc.jpg").absolutePath, store.file("abc.jpg").absolutePath)
    }
}
