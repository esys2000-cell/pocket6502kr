package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A packed disk (a `.zip` or a `.gz`): unpacked, read-only, and saying why ([PackedDisks]). */
class PackedDisksTest {
    @get:Rule val folders = TemporaryFolder()

    private val packed = PackedDisks(OrbModel.MARK_I.terms)

    @Test
    fun aZipsDiskIsUnpackedReadOnlyAndStaysProtected() {
        val zip = folders.newFile("game.zip").apply {
            ZipOutputStream(outputStream()).use { it.putNextEntry(ZipEntry("game.dsk")); it.write(DISK) }
        }
        val file = packed.coreFile(zip.path, OrbSlots.D1, folders.newFolder())
        val disk = File(file.path)
        assertTrue(DISK.contentEquals(disk.readBytes()))
        assertFalse("its writes would never reach the zip", disk.canWrite())
        assertEquals(packed.staysProtected, file.staysProtected)
        assertTrue("it names the machine", "The ${OrbModel.MARK_I.terms.machine} runs it" in packed.staysProtected)
    }

    @Test
    fun aGzsDiskIsUnpackedReadOnlyAndStaysProtected() {
        val gz = folders.newFile("game.dsk.gz").apply { GZIPOutputStream(outputStream()).use { it.write(DISK) } }
        val file = packed.coreFile(gz.path, OrbSlots.D1, folders.newFolder())
        val disk = File(file.path)
        assertEquals("a disk of the kind it's named after", "dsk", disk.extension)
        assertTrue(DISK.contentEquals(disk.readBytes()))
        assertFalse("a core's own copy of a .gz keeps no save", disk.canWrite())
        assertEquals(packed.staysProtected, file.staysProtected)
    }

    @Test
    fun anyOtherDiskIsGivenAsItIs() {
        val file = packed.coreFile("/games/game.dsk", OrbSlots.D1, folders.newFolder())
        assertEquals(CoreFile("/games/game.dsk"), file)
        assertNull(file.staysProtected)
    }

    private companion object {
        val DISK = ByteArray(143_360) { (it % 251).toByte() }
    }
}
