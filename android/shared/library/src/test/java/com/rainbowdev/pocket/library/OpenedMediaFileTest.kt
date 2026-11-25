package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.media.DiskUnpack
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.zip.GZIPOutputStream

/** A folder's file as the families read it to recognise it ([OpenedMediaFile]): opened only when read. */
class OpenedMediaFileTest {
    @get:Rule val folders = TemporaryFolder()

    private val unpack = DiskUnpack(setOf("dsk"))
    private val disk = ByteArray(4_096) { (it % 251).toByte() }
    private var opens = 0

    private fun file(name: String, bytes: ByteArray): OpenedMediaFile {
        val stored = File(folders.root, name).apply { writeBytes(bytes) }
        val diskName = name.removeSuffix(".gz")
        val size = if (name.endsWith(".gz")) -1L else bytes.size.toLong()
        return OpenedMediaFile(name, diskName, size, unpack, maxBytes = 1_000_000) { opens++; FileInputStream(stored) }
    }

    @Test
    fun itIsntOpenedUntilAFamilyReadsIt() {
        file("Lode.dsk", disk).use { media ->
            assertFalse(media.opened)
            assertEquals(0, opens)
            assertArrayEquals(disk.copyOfRange(100, 110), media.read(100, 10))
            assertArrayEquals("one opening serves every read", disk.copyOfRange(0, 4), media.read(0, 4))
            assertEquals(1, opens)
            assertTrue(media.opened)
        }
    }

    @Test
    fun aReadPastTheEndIsNull() {
        file("Lode.dsk", disk).use { assertNull(it.read(4_090, 10)) }
    }

    @Test
    fun aPackedFileIsReadAsItsDisk() {
        val gz = java.io.ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(disk) } }.toByteArray()
        file("Lode.dsk.gz", gz).use { media ->
            assertEquals(-1L, media.size)
            assertArrayEquals(disk.copyOfRange(4_000, 4_096), media.read(4_000, 96))
            assertArrayEquals(disk.copyOfRange(0, 8), media.read(0, 8))
            assertEquals("unpacked once", 1, opens)
        }
    }

    @Test
    fun aFileThatCantBeOpenedReadsAsNothing() {
        val media = OpenedMediaFile("Gone.dsk", "Gone.dsk", 10L, unpack, 1_000) { opens++; throw IOException("gone") }
        assertNull(media.read(0, 4))
        assertNull(media.read(0, 4))
        assertEquals("not tried again", 1, opens)
    }
}
