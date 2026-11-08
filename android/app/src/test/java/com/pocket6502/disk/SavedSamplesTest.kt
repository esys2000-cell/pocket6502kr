package com.pocket6502.disk

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Saves as 0.9.0 stored them (src/test/resources/saves, written by its
 * [BookmarkCodec]): every one must still load, the same, after any change
 * to how saves are kept (SHARED_MODULES_DESIGN.md section 6).
 */
class SavedSamplesTest {
    private fun sample(name: String): GameBookmark =
        BookmarkCodec.decode(JSONObject(requireNotNull(javaClass.classLoader?.getResource("saves/$name")).readText()))

    @Test
    fun aFloppySaveLoads() {
        val save = sample("save-0.9.0-floppy.json")
        assertEquals("Lode Runner.dsk", save.diskName)
        assertEquals("a".repeat(64), save.diskHash)
        assertEquals("Games/Lode Runner.dsk", save.diskPath)
        assertFalse(save.diskWriteProtected)
        assertNull(save.disk2Name)
        assertNull(save.hdName)
        assertEquals(3, save.appleModelId)
        assertEquals(1, save.videoModeIndex)
        assertEquals(70, save.mockingboardVolume)
        assertEquals("Lode Runner", save.gameDisplayName)
        assertNull(save.iigsRom)
    }

    @Test
    fun aTwoDiskSaveLoadsBothDrives() {
        val save = sample("save-0.9.0-two-disks.json")
        assertEquals("Ultima IV Side 1.dsk", save.diskName)
        assertEquals("Ultima IV Side 2.dsk", save.disk2Name)
        assertEquals("c".repeat(64), save.disk2Hash)
        assertEquals("Games/Ultima IV Side 2.dsk", save.disk2Path)
        assertTrue("D1 was write-protected", save.diskWriteProtected)
        assertFalse(save.disk2WriteProtected)
        assertEquals("applesoft,english", save.wordLists)
        assertEquals("SPLIT", save.fullReturnMode)
        assertEquals(1.25f, save.viewportScale)
        assertEquals(listOf("Ultima IV Side 1.dsk", "Ultima IV Side 2.dsk"), save.gameDisks)
    }

    @Test
    fun aHardDiskOnlySaveLoadsWithNothingInD1() {
        val save = sample("save-0.9.0-hard-disk.json")
        assertFalse(save.hasDisk1)
        assertEquals("Total Replay.hdv", save.hdName)
        assertEquals("d".repeat(64), save.hdHash)
        assertEquals("HD/Total Replay.hdv", save.hdPath)
        assertFalse(save.noDisksInDrives)
    }

    @Test
    fun aIigsSessionLoadsOnItsRom() {
        val save = sample("save-0.9.0-iigs.json")
        assertTrue("the last session", save.hidden)
        assertEquals(4, save.appleModelId)
        assertEquals("01", save.iigsRom)
        assertEquals("System 6.0.4.po", save.diskName)
        assertNull("the System disk isn't from the disk folder", save.diskPath)
        assertEquals("Alien Mind.2mg", save.disk2Name)
        assertTrue(save.disk2WriteProtected)
        assertEquals("Alien Mind", save.gameDisplayName)
    }

    @Test
    fun everySampleSavesAgainAsItLoaded() {
        for (name in SAMPLES) {
            val loaded = sample(name)
            assertEquals(name, loaded, BookmarkCodec.decode(BookmarkCodec.encode(loaded)))
        }
    }

    private companion object {
        val SAMPLES = listOf(
            "save-0.9.0-floppy.json", "save-0.9.0-two-disks.json", "save-0.9.0-hard-disk.json", "save-0.9.0-iigs.json"
        )
    }
}
