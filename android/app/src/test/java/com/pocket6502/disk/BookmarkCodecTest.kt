package com.pocket6502.disk

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The save format's versions: each save is upgraded a step at a time, then decoded at the current one. */
class BookmarkCodecTest {

    /** Steps that each record they ran, by renaming `name` to show the path taken. */
    private fun step(from: Int) = SaveUpgrade(from) { save ->
        JsonObject(save + ("name" to JsonPrimitive("${(save["name"] as? JsonPrimitive)?.content.orEmpty()}$from")))
    }

    private val codec = BookmarkCodec((0 until BookmarkCodec.CURRENT_VERSION).map(::step))

    private fun stored(version: Int?) = buildJsonObject {
        put("id", "s")
        version?.let { put("formatVersion", it) }
    }

    @Test
    fun anUnversionedSaveRunsEveryStepInOrder() {
        val steps = (0 until BookmarkCodec.CURRENT_VERSION).joinToString("")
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
        val onlyTheLast = BookmarkCodec(listOf(step(BookmarkCodec.CURRENT_VERSION - 1)))
        assertNull(onlyTheLast.decode(stored(null)))
    }

    @Test
    fun aSaveWithoutAnIdIsntRead() {
        assertNull(codec.decode(buildJsonObject { put("formatVersion", BookmarkCodec.CURRENT_VERSION) }))
    }

    @Test
    fun aSaveComesBackAsItWasWritten() {
        val save = GameBookmark(id = "b", name = "Karateka", modelId = 3, speedPercent = 200, hidden = true)
        assertEquals(save, codec.decode(codec.encode(save)))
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
    fun aStepFromTheCurrentVersionIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { BookmarkCodec(listOf(step(BookmarkCodec.CURRENT_VERSION))) }
    }
}
