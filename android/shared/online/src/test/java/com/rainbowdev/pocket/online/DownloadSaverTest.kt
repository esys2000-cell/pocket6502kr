package com.rainbowdev.pocket.online

import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DownloadSaverTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val folder = FakeDiskFolder("Games/")
    private val games = DiskPlace.root(folder).inside("Games", folder.idOf("Games"))
    private val saver = DownloadSaver(ORB_MEDIA)

    private fun download(bytes: ByteArray) = tmp.newFile().apply { writeBytes(bytes) }

    /** A zip of [files], by name. */
    private fun zip(vararg files: Pair<String, ByteArray>): File = tmp.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { out ->
            for ((name, bytes) in files) {
                out.putNextEntry(ZipEntry(name))
                out.write(bytes)
                out.closeEntry()
            }
        }
    }

    @Test
    fun aFileIsSavedWholeUnderItsName() {
        saver.saveWhole(download(byteArrayOf(1, 2)), "Karateka.dsk", games, replace = false)
        assertArrayEquals(byteArrayOf(1, 2), folder.bytes("Games/Karateka.dsk"))
        assertTrue(saver.isInFolder(games, "Karateka.dsk"))
    }

    @Test
    fun replacingWritesOverTheFileAlreadyThere() {
        folder.add("Games/Karateka.dsk")
        saver.saveWhole(download(byteArrayOf(3)), "Karateka.dsk", games, replace = true)
        assertArrayEquals(byteArrayOf(3), folder.bytes("Games/Karateka.dsk"))
        assertEquals(setOf("Games", "Games/Karateka.dsk"), folder.paths)
    }

    @Test
    fun aFailedSaveLeavesNoFileItMadeBehind() {
        folder.writeFailure = IOException("full")
        assertThrows(SaveToFolderException::class.java) {
            saver.saveWhole(download(byteArrayOf(1)), "Karateka.dsk", games, replace = false)
        }
        assertFalse(folder.exists("Games/Karateka.dsk"))
    }

    @Test
    fun aZipsDisksAreUnpackedAndAClashKeptWhenSkipped() {
        folder.add("Games/Side B.dsk")
        val zip = zip("Game/Side A.dsk" to byteArrayOf(1), "Game/Side B.dsk" to byteArrayOf(2), "Game/readme.txt" to byteArrayOf(9))
        val disks = saver.disksIn(saver.zipFileNames(zip)!!)
        assertEquals(listOf("Side A.dsk", "Side B.dsk"), disks)

        val unpacked = saver.unpack(zip, disks, games, saver.folderFiles(games), skipClashes = true)

        assertEquals(listOf(UnpackedDisk("Side A.dsk"), UnpackedDisk("Side B.dsk", kept = true)), unpacked)
        assertArrayEquals(byteArrayOf(1), folder.bytes("Games/Side A.dsk"))
        assertArrayEquals("the user's disk is kept", ByteArray(0), folder.bytes("Games/Side B.dsk"))
        assertFalse(folder.exists("Games/readme.txt"))
    }

    @Test
    fun aDiskOverTheLargestSizeStopsTheUnpackAndTheDisksItMadeGo() {
        val small = DownloadSaver(OnlineMedia(setOf("dsk"), largestBytes = 2))
        val zip = zip("A.dsk" to byteArrayOf(1), "B.dsk" to byteArrayOf(1, 2, 3))
        assertThrows(SaveToFolderException::class.java) {
            small.unpack(zip, listOf("A.dsk", "B.dsk"), games, emptyMap(), skipClashes = false)
        }
        assertEquals(setOf("Games"), folder.paths)
    }

    @Test
    fun aFileThatIsntAZipHasNoZipFiles() {
        assertNull(saver.zipFileNames(download(byteArrayOf(1, 2, 3))))
    }
}
