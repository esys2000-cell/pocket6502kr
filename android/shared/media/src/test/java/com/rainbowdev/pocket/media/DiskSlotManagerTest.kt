package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What the app's drives do with the user's files, past what every [Drives] does ([DrivesContract]). */
class DiskSlotManagerTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val files by lazy { FolderUserFiles(temp.newFolder("user")) }
    private val work by lazy { temp.newFolder("work") }
    private val drives by lazy { DiskSlotManager(work, files, OrbSlots.ALL) }
    private val d1 = OrbSlots.D1.id
    private val disk = ByteArray(1024) { it.toByte() }

    private fun mountGame(): String = files.add("Game.dsk", disk).also { drives.mount(it, d1, "Game.dsk", null) }

    /** What a game writes to its disk while it runs. */
    private fun gameWrites(): ByteArray {
        val written = disk.copyOf().also { it[100] = 7 }
        drives.workingCopy(d1)!!.writeBytes(written)
        return written
    }

    @Test
    fun whatTheGameWroteReachesTheUsersFile() {
        val uri = mountGame()
        val written = gameWrites()
        assertEquals(WriteBackResult.Written("Game.dsk"), drives.writeBack(d1))
        assertArrayEquals(written, files.bytesAt(uri))
    }

    @Test
    fun anUnchangedDiskIsntWritten() {
        mountGame()
        assertEquals(WriteBackResult.Unchanged, drives.writeBack(d1))
    }

    @Test
    fun changesThatCantReachTheUsersFileAreKept() {
        val uri = mountGame()
        files.unwritable += uri
        val written = gameWrites()
        assertTrue(drives.writeBack(d1) is WriteBackResult.Rescued)
        val kept = File(work, DiskSlotManager.RESCUE_DIR).listFiles()!!.single()
        assertArrayEquals(written, kept.readBytes())
    }

    @Test
    fun aSavesCopyPutsTheUsersFileBackAsItWas() {
        val uri = files.add("Game.dsk", disk.copyOf().also { it[0] = 9 })
        val copy = temp.newFile("saved.dsk").apply { writeBytes(disk) }
        drives.mountCopy(copy, d1, "Game.dsk", uri, drives.hashOf(uri), null)
        assertEquals(WriteBackResult.Written("Game.dsk"), drives.writeBack(d1))
        assertArrayEquals(disk, files.bytesAt(uri))
    }

    @Test
    fun aZipWithNoDiskItsDriveTakesIsRefused() {
        val zip = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { it.putNextEntry(ZipEntry("readme.txt")); it.write(1) }
        }.toByteArray()
        val uri = files.add("Notes.zip", zip)
        assertThrows(DiskUnsupportedException::class.java) { drives.stage(uri, d1, "Notes.zip") }
        assertTrue(work.listFiles()!!.isEmpty())
    }
}
