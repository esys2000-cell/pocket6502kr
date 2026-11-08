package com.pocket6502.core

import com.pocket6502.disk.BookmarkCodec
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.SavedMedium
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Apple's save upgrades: 0.9.0's fixed drive fields and names in, the current format out. */
class AppleSavesTest {
    private val codec = AppleSaves.codec

    /** An unversioned save with [fields]. */
    private fun old(fields: JsonObjectBuilder.() -> Unit): GameBookmark =
        requireNotNull(codec.decode(buildJsonObject { put("id", "s"); fields() }))

    @Test
    fun emptyOldNamesAndLinksAreNoDisk() {
        val save = old { put("diskUri", ""); put("diskName", ""); put("hdHash", "h") }
        assertEquals(listOf(HD), save.media.map { it.slot })
        assertFalse(save.noDisksInDrives)
    }

    @Test
    fun anOldDriveWithOnlyAHashStillComesBack() {
        val d2 = old { put("disk2Hash", "h2") }.medium(D2)!!
        assertNull(d2.name)
        assertNull(d2.uri)
        assertEquals("h2", d2.hash)
    }

    @Test
    fun anOldSaveWithNoDrivesHasNoMedia() {
        val save = old { put("gameTitle", "Prince of Persia") }
        assertTrue(save.noDisksInDrives)
        assertEquals("Prince of Persia", save.gameDisplayName)
    }

    @Test
    fun theOldNamesComeBackUnderTheSharedOnes() {
        val save = old { put("appleModelId", 4); put("mockingboardVolume", 70); put("iigsRom", "01") }
        assertEquals(4, save.modelId)
        assertEquals(70, save.soundCardVolume)
        assertEquals("01", save.romChoice)
    }

    /** The builds between A7 and R1 wrote `media` and the Apple's names, with no version. */
    @Test
    fun anUnversionedSaveWithMediaKeepsItsMedia() {
        val save = old {
            putJsonArray("media") { addJsonObject { put("slot", HD.number); put("name", "Total Replay.hdv") } }
            put("appleModelId", 2)
        }
        assertEquals(listOf(SavedMedium(HD, "Total Replay.hdv")), save.media)
        assertEquals(2, save.modelId)
    }

    @Test
    fun aNewSaveKeepsEveryDriveAndItsOrder() {
        val save = GameBookmark(id = "n", modelId = 4, romChoice = "01", media = listOf(
            SavedMedium(HD, "Total Replay.hdv", "content://h", "h", "HD/Total Replay.hdv"),
            SavedMedium(D1, "A.dsk", writeProtected = true)
        ))
        val written: JsonObject = codec.encode(save)
        assertEquals(BookmarkCodec.CURRENT_VERSION, written.getValue("formatVersion").jsonPrimitive.int)
        assertFalse("diskName" in written)
        assertFalse("appleModelId" in written)
        val hd = written.getValue("media").jsonArray[0].jsonObject
        assertEquals("write protection off is written too", false, hd.getValue("writeProtected").jsonPrimitive.boolean)
        assertEquals(save, codec.decode(written))
    }
}
