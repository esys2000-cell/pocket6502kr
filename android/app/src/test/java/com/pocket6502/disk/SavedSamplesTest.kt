package com.pocket6502.disk

import com.pocket6502.core.AppleSaves
import com.pocket6502.core.AppleSlots.D1
import com.pocket6502.core.AppleSlots.D2
import com.pocket6502.core.AppleSlots.HD
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Saves as 0.9.0 stored them (src/test/resources/saves, written by its
 * [BookmarkCodec], with fixed `disk*`, `disk2*` and `hd*` fields): every
 * one must still load, the same, after any change to how saves are kept
 * (SHARED_MODULES_DESIGN.md section 6).
 */
class SavedSamplesTest {
    private val codec = AppleSaves.codec

    private fun json(name: String) = JSONObject(requireNotNull(javaClass.classLoader?.getResource("saves/$name")).readText())
    private fun sample(name: String): GameBookmark = codec.decode(json(name))

    @Test
    fun aFloppySaveLoads() {
        val save = sample("save-0.9.0-floppy.json")
        val d1 = save.medium(D1.id)!!
        assertEquals("Lode Runner.dsk", d1.name)
        assertEquals("a".repeat(64), d1.hash)
        assertEquals("Games/Lode Runner.dsk", d1.path)
        assertTrue(d1.uri!!.endsWith("Games%2FLode%20Runner.dsk"))
        assertFalse(d1.writeProtected)
        assertEquals(listOf(D1.id), save.media.map { it.slot })
        assertEquals(3, save.appleModelId)
        assertEquals(1, save.videoModeIndex)
        assertEquals(70, save.mockingboardVolume)
        assertEquals("Lode Runner", save.gameDisplayName)
        assertNull(save.iigsRom)
    }

    @Test
    fun aTwoDiskSaveLoadsBothDrives() {
        val save = sample("save-0.9.0-two-disks.json")
        assertEquals(listOf(D1.id, D2.id), save.media.map { it.slot })
        assertEquals("Ultima IV Side 1.dsk", save.medium(D1.id)?.name)
        val d2 = save.medium(D2.id)!!
        assertEquals("Ultima IV Side 2.dsk", d2.name)
        assertEquals("c".repeat(64), d2.hash)
        assertEquals("Games/Ultima IV Side 2.dsk", d2.path)
        assertTrue("D1 was write-protected", save.medium(D1.id)!!.writeProtected)
        assertFalse(d2.writeProtected)
        assertEquals("applesoft,english", save.wordLists)
        assertEquals("SPLIT", save.fullReturnMode)
        assertEquals(1.25f, save.viewportScale)
        assertEquals(listOf("Ultima IV Side 1.dsk", "Ultima IV Side 2.dsk"), save.gameDisks)
    }

    @Test
    fun aHardDiskOnlySaveLoadsWithNothingInD1() {
        val save = sample("save-0.9.0-hard-disk.json")
        assertEquals(listOf(HD.id), save.media.map { it.slot })
        val hd = save.medium(HD.id)!!
        assertEquals("Total Replay.hdv", hd.name)
        assertEquals("d".repeat(64), hd.hash)
        assertEquals("HD/Total Replay.hdv", hd.path)
        assertFalse(save.noDisksInDrives)
    }

    @Test
    fun aIigsSessionLoadsOnItsRom() {
        val save = sample("save-0.9.0-iigs.json")
        assertTrue("the last session", save.hidden)
        assertEquals(4, save.appleModelId)
        assertEquals("01", save.iigsRom)
        assertEquals("System 6.0.4.po", save.medium(D1.id)?.name)
        assertNull("the System disk isn't from the disk folder", save.medium(D1.id)?.path)
        assertEquals("Alien Mind.2mg", save.medium(D2.id)?.name)
        assertTrue(save.medium(D2.id)!!.writeProtected)
        assertEquals("Alien Mind", save.gameDisplayName)
    }

    @Test
    fun everySampleSavesAgainAsItLoaded() {
        for (name in SAMPLES) {
            val loaded = sample(name)
            assertEquals(name, loaded, codec.decode(codec.encode(loaded)))
        }
    }

    /** Saved again, an old save keeps its drives in `media` only (the one rewrite, section 6). */
    @Test
    fun anOldSaveIsWrittenBackWithItsMediaListOnly() {
        for (name in SAMPLES) {
            val written = codec.encode(sample(name))
            assertTrue(name, written.has("media"))
            for (old in LEGACY_FIELDS) assertFalse("$name still has $old", written.has(old))
            for (kept in listOf("appleModelId", "videoModeIndex", "mockingboardVolume", "speedPercent", "lastPlayed")) {
                assertEquals("$name: $kept", json(name).opt(kept), written.opt(kept))
            }
        }
    }

    private companion object {
        val LEGACY_FIELDS = listOf("disk", "disk2", "hd").flatMap { drive ->
            listOf("Uri", "Name", "Hash", "Path", "WriteProtected").map { drive + it }
        }

        val SAMPLES = listOf(
            "save-0.9.0-floppy.json", "save-0.9.0-two-disks.json", "save-0.9.0-hard-disk.json", "save-0.9.0-iigs.json"
        )
    }
}
