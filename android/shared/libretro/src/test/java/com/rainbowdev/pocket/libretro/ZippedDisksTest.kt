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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** A zip's disk for a core that opens no zips: unpacked, read-only, and saying why ([ZippedDisks]). */
class ZippedDisksTest {
    @get:Rule val folders = TemporaryFolder()

    private val zipped = ZippedDisks(OrbModel.MARK_I.terms)

    @Test
    fun aZipsDiskIsUnpackedReadOnlyAndStaysProtected() {
        val zip = folders.newFile("game.zip").apply {
            ZipOutputStream(outputStream()).use { it.putNextEntry(ZipEntry("game.dsk")); it.write(DISK) }
        }
        val file = zipped.coreFile(zip.path, OrbSlots.D1, folders.newFolder())
        val disk = File(file.path)
        assertTrue(DISK.contentEquals(disk.readBytes()))
        assertFalse("its writes would never reach the zip", disk.canWrite())
        assertEquals(zipped.staysProtected, file.staysProtected)
        assertTrue("it names the machine", "The ${OrbModel.MARK_I.terms.machine} runs it" in zipped.staysProtected)
    }

    @Test
    fun anyOtherDiskIsGivenAsItIs() {
        val file = zipped.coreFile("/games/game.dsk", OrbSlots.D1, folders.newFolder())
        assertEquals(CoreFile("/games/game.dsk"), file)
        assertNull(file.staysProtected)
    }

    private companion object {
        val DISK = ByteArray(143_360) { (it % 251).toByte() }
    }
}
