package com.pocket6502.apple.disk

import com.pocket6502.apple.core.AppleSaves
import com.pocket6502.apple.core.AppleSlots.D1
import com.pocket6502.apple.core.AppleSlots.D2
import com.pocket6502.apple.core.AppleSlots.HD
import com.rainbowdev.pocket.saves.BookmarkCodec
import com.rainbowdev.pocket.saves.GameBookmark
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Saves as 0.9.0 stored them (src/test/resources/saves: unversioned, with
 * fixed `disk*`, `disk2*` and `hd*` fields and the Apple's names): every
 * one must still load, the same, after any change to how saves are kept
 * (SHARED_MODULES_DESIGN.md section 6).
 */
class SavedSamplesTest {
    private val codec = BookmarkCodec(AppleSaves.upgrades)

    private fun json(name: String): JsonObject =
        Json.parseToJsonElement(requireNotNull(javaClass.classLoader?.getResource("saves/$name")).readText()).jsonObject
    private fun sample(name: String): GameBookmark = requireNotNull(codec.decode(json(name)))

    @Test
    fun aFloppySaveLoads() {
        val save = sample("save-0.9.0-floppy.json")
        val d1 = save.media[D1.id]!!
        assertEquals("Lode Runner.dsk", d1.name)
        assertEquals("a".repeat(64), d1.hash)
        assertEquals("Games/Lode Runner.dsk", d1.path)
        assertTrue(d1.uri!!.endsWith("Games%2FLode%20Runner.dsk"))
        assertFalse(d1.writeProtected)
        assertEquals(listOf(D1.id), save.media.keys.toList())
        assertEquals(3, save.modelId)
        assertEquals(1, save.videoModeIndex)
        assertEquals(70, save.soundCardVolume)
        assertEquals("Lode Runner", save.gameDisplayName)
        assertNull(save.romChoice)
    }

    @Test
    fun aTwoDiskSaveLoadsBothDrives() {
        val save = sample("save-0.9.0-two-disks.json")
        assertEquals(listOf(D1.id, D2.id), save.media.keys.toList())
        assertEquals("Ultima IV Side 1.dsk", save.media[D1.id]?.name)
        val d2 = save.media[D2.id]!!
        assertEquals("Ultima IV Side 2.dsk", d2.name)
        assertEquals("c".repeat(64), d2.hash)
        assertEquals("Games/Ultima IV Side 2.dsk", d2.path)
        assertTrue("D1 was write-protected", save.media[D1.id]!!.writeProtected)
        assertFalse(d2.writeProtected)
        assertEquals("applesoft,english", save.wordLists)
        assertEquals("SPLIT", save.fullReturnMode)
        assertEquals(1.25f, save.viewportScale)
        assertEquals(listOf("Ultima IV Side 1.dsk", "Ultima IV Side 2.dsk"), save.gameDisks)
    }

    @Test
    fun aHardDiskOnlySaveLoadsWithNothingInD1() {
        val save = sample("save-0.9.0-hard-disk.json")
        assertEquals(listOf(HD.id), save.media.keys.toList())
        val hd = save.media[HD.id]!!
        assertEquals("Total Replay.hdv", hd.name)
        assertEquals("d".repeat(64), hd.hash)
        assertEquals("HD/Total Replay.hdv", hd.path)
        assertFalse(save.noDisksInDrives)
    }

    @Test
    fun aIigsSessionLoadsOnItsRom() {
        val save = sample("save-0.9.0-iigs.json")
        assertTrue("the last session", save.hidden)
        assertEquals(4, save.modelId)
        assertEquals("01", save.romChoice)
        assertEquals("System 6.0.4.po", save.media[D1.id]?.name)
        assertNull("the System disk isn't from the disk folder", save.media[D1.id]?.path)
        assertEquals("Alien Mind.2mg", save.media[D2.id]?.name)
        assertTrue(save.media[D2.id]!!.writeProtected)
        assertEquals("Alien Mind", save.gameDisplayName)
    }

    @Test
    fun everySampleSavesAgainAsItLoaded() {
        for (name in SAMPLES) {
            val loaded = sample(name)
            assertEquals(name, loaded, codec.decode(codec.encode(loaded)))
        }
    }

    /** Saved again, an old save is written at the current version: `media` and the shared names only. */
    @Test
    fun anOldSaveIsWrittenBackInTheCurrentFormat() {
        for (name in SAMPLES) {
            val old = json(name)
            val written = codec.encode(sample(name))
            assertEquals(name, BookmarkCodec.CURRENT_VERSION, written["formatVersion"]?.jsonPrimitive?.int)
            assertTrue(name, "media" in written)
            for (gone in LEGACY_FIELDS + RENAMED.keys) assertFalse("$name still has $gone", gone in written)
            for ((was, now) in RENAMED) assertEquals("$name: $was", old[was], written[now])
            for (kept in listOf("videoModeIndex", "speedPercent", "lastPlayed")) {
                assertEquals("$name: $kept", old[kept], written[kept])
            }
        }
    }

    private companion object {
        val RENAMED = mapOf("appleModelId" to "modelId", "mockingboardVolume" to "soundCardVolume")

        val LEGACY_FIELDS = listOf("disk", "disk2", "hd").flatMap { drive ->
            listOf("Uri", "Name", "Hash", "Path", "WriteProtected").map { drive + it }
        }

        val SAMPLES = listOf(
            "save-0.9.0-floppy.json", "save-0.9.0-two-disks.json", "save-0.9.0-hard-disk.json", "save-0.9.0-iigs.json"
        )
    }
}
