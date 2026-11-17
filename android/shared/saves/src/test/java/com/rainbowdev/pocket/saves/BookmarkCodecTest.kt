package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.storage.FormatUpgrade
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The save format's versions: each save is upgraded a step at a time, then decoded at the current one. */
class BookmarkCodecTest {

    /** Steps that each record they ran, by renaming `name` to show the path taken. */
    private fun step(from: Int) = FormatUpgrade(from) { save ->
        JsonObject(save + ("name" to JsonPrimitive("${(save["name"] as? JsonPrimitive)?.content.orEmpty()}$from")))
    }

    /** The versions a family's steps upgrade from; 2 → 3 (media by slot) is the codec's own. */
    private val familyVersions = 0 until 2

    private val codec = BookmarkCodec(familyVersions.map(::step))

    private fun stored(version: Int?) = buildJsonObject {
        put("id", "s")
        version?.let { put("formatVersion", it) }
    }

    @Test
    fun anUnversionedSaveRunsEveryStepInOrder() {
        val steps = familyVersions.joinToString("")
        assertEquals(steps, codec.decode(stored(null))?.name)
    }

    @Test
    fun aSaveRunsOnlyTheStepsFromItsVersion() {
        assertEquals("1", codec.decode(stored(1))?.name)
        assertEquals("", codec.decode(stored(BookmarkCodec.CURRENT_VERSION))?.name)
    }

    @Test
    fun aSaveFromANewerVersionIsntRead() {
        assertNull(codec.decode(stored(BookmarkCodec.CURRENT_VERSION + 1)))
    }

    @Test
    fun aVersionNoStepUpgradesIsntRead() {
        val onlyTheLast = BookmarkCodec(listOf(step(familyVersions.last)))
        assertNull(onlyTheLast.decode(stored(null)))
    }

    @Test
    fun aSaveWithoutAnIdIsntRead() {
        assertNull(codec.decode(buildJsonObject { put("formatVersion", BookmarkCodec.CURRENT_VERSION) }))
    }

    @Test
    fun aSaveComesBackAsItWasWritten() {
        val save = GameBookmark(id = "b", name = "Karateka", modelId = 3, speedPercent = 200, controlPorts = listOf("1351", "joystick-1"), hidden = true)
        assertEquals(save, codec.decode(codec.encode(save)))
    }

    @Test
    fun aSaveFromBeforeTheControlPortsWereRecordedHasNone() {
        assertNull(codec.decode(stored(BookmarkCodec.CURRENT_VERSION))!!.controlPorts)
    }

    @Test
    fun aSaveHoldsItsDefaultValuesAndLeavesOutUnsetOnes() {
        val written = codec.encode(GameBookmark(id = "b", name = "Karateka"))
        // A default the clock gives would otherwise be read back as the time it's read.
        assertTrue("lastPlayed" in written)
        assertTrue("hidden" in written)
        assertFalse("profileId" in written)
    }

    @Test
    fun twoStepsFromOneVersionAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { BookmarkCodec(listOf(step(0), step(0))) }
    }

    @Test
    fun aFamilyStepFromOneOfTheCodecsOwnIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { BookmarkCodec(listOf(step(2))) }
    }

    /** 2 → 3: a list of media, each naming its slot, becomes media by slot; of two for one slot the first stays. */
    @Test
    fun aVersion2SavesMediaListBecomesMediaBySlot() {
        val save = codec.decode(buildJsonObject {
            put("id", "s")
            put("formatVersion", 2)
            putJsonArray("media") {
                addJsonObject { put("slot", 3); put("name", "Nox.hdv") }
                addJsonObject { put("slot", 1); put("name", "A.dsk"); put("writeProtected", true) }
                addJsonObject { put("slot", 1); put("name", "B.dsk") }
            }
        })!!
        assertEquals(mapOf(SlotId(3) to SavedMedium("Nox.hdv"), SlotId(1) to SavedMedium("A.dsk", writeProtected = true)), save.media)
        assertEquals(listOf(SlotId(3), SlotId(1)), save.media.keys.toList())
        val written = codec.encode(save).getValue("media").jsonObject
        assertEquals(listOf("3", "1"), written.keys.toList())
    }

    @Test
    fun aStepFromTheCurrentVersionIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { BookmarkCodec(listOf(step(BookmarkCodec.CURRENT_VERSION))) }
    }
}
