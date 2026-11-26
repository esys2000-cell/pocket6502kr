package com.rainbowdev.pocket.amiga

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

/** The file PUAE is given for each kind of disk ([AmigaPackedDisks]), and whether it stays write-protected. */
class AmigaPackedDisksTest {
    @get:Rule val folders = TemporaryFolder()

    private val machine = AmigaMachine()
    private val engineFolder by lazy { folders.newFolder("engine") }

    private fun disk(name: String, bytes: ByteArray = WritingDisk.adf()) = folders.newFile(name).apply { writeBytes(bytes) }

    @Test
    fun anAdfGoesInAsItIsAndCanBeWrittenTo() {
        val adf = disk("game.adf")
        val file = machine.coreFile(AmigaSlots.DF0.id, adf.path, engineFolder)
        assertEquals("the working copy itself: the Amiga's writes reach it", adf.path, file.path)
        assertNull("WRITE PROTECT is the user's", file.staysProtected)
    }

    @Test
    fun aPackedDiskGoesInAsItIsAndStaysWriteProtectedSayingWhy() {
        for (name in listOf("game.adz", "game.dms")) {
            val packed = disk(name, byteArrayOf(1, 2, 3))
            val file = machine.coreFile(AmigaSlots.DF0.id, packed.path, engineFolder)
            assertEquals("$name: PUAE opens it write-protected itself (AmigaPackedDiskWriteTest)", packed.path, file.path)
            assertEquals("$name: says why, when WRITE PROTECT is turned off", AmigaPackedDisks.staysProtected, file.staysProtected)
        }
    }

    @Test
    fun aGzippedAdfIsUnpackedReadOnly() {
        val gz = folders.newFile("game.adf.gz")
        GZIPOutputStream(gz.outputStream()).use { it.write(WritingDisk.adf()) }
        val file = machine.coreFile(AmigaSlots.DF0.id, gz.path, engineFolder)
        assertEquals("the .adf inside", "adf", File(file.path).extension)
        assertFalse("read-only", File(file.path).canWrite())
        assertTrue("stays write-protected, saying why", file.staysProtected!!.contains(".gz"))
    }

    @Test
    fun aZipsDiskIsUnpackedReadOnly() {
        val zip = folders.newFile("game.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("game.adf"))
            out.write(WritingDisk.adf())
        }
        val file = machine.coreFile(AmigaSlots.DF0.id, zip.path, engineFolder)
        assertTrue("the disk inside", file.path.endsWith(".adf"))
        assertFalse("read-only", File(file.path).canWrite())
        assertTrue("stays write-protected, saying why", file.staysProtected!!.contains(".zip"))
    }
}
