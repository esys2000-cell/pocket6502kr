package com.rainbowdev.pocket.core.storage

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** A stored format's versions: upgrade steps, files with no version, and newer files by policy. */
class VersionedFormatTest {

    @Serializable
    data class Note(val text: String = "", val pinned: Boolean = false)

    /** 1 → 2 renames `body` to `text`; 2 → 3 only added `pinned`. */
    private val steps = listOf(
        FormatUpgrade(from = 1) { file -> JsonObject(file - "body" + ("text" to (file["body"] ?: JsonPrimitive("")))) },
        FormatUpgrade.unchanged(from = 2)
    )

    private fun format(newer: VersionedFormat.Newer = VersionedFormat.Newer.Refused("newer"), unversioned: Int? = null) =
        VersionedFormat(Note.serializer(), current = 3, steps, newer, label = "note", unversioned = unversioned)

    private fun stored(version: Int?, build: JsonObjectBuilder.() -> Unit = {}) = buildJsonObject {
        version?.let { put("schemaVersion", it) }
        build()
    }

    @Test
    fun anOlderFileIsUpgradedThenDecoded() {
        assertEquals(Note("hi"), format().decode(stored(1) { put("body", "hi") }))
        assertEquals(Note("hi", pinned = true), format().decode(stored(3) { put("text", "hi"); put("pinned", true) }))
    }

    @Test
    fun aFileIsWrittenWithItsVersion() {
        val written = format().encode(Note("hi"))
        assertEquals(3, written.getValue("schemaVersion").jsonPrimitive.int)
        assertEquals(2, format().encode(Note("hi"), version = 2).getValue("schemaVersion").jsonPrimitive.int)
        assertThrows(IllegalArgumentException::class.java) { format().encode(Note(), version = 4) }
    }

    @Test
    fun aRefusedNewerFileSaysWhy() {
        val e = assertThrows(IllegalArgumentException::class.java) { format().decode(stored(4)) }
        assertEquals("newer", e.message)
    }

    @Test
    fun aNewerFileReadForWhatsKnownIsNeverWrittenOver() {
        val newer = stored(4) { put("text", "hi"); put("colour", "red") }
        val reads = format(VersionedFormat.Newer.ReadKnown)
        assertEquals(Note("hi"), reads.decode(newer))
        assertFalse(reads.mayWriteOver(newer))
        assertTrue(reads.mayWriteOver(stored(3)))
    }

    @Test
    fun aFileOlderThanTheFirstStepIsntRead() {
        val e = assertThrows(IllegalArgumentException::class.java) { format().decode(stored(0)) }
        assertEquals("Unsupported note 0", e.message)
    }

    @Test
    fun aFileWithNoVersionIsTheUnversionedOneOrNotOneOfThese() {
        assertEquals(Note("hi"), format(unversioned = 1).decode(stored(null) { put("body", "hi") }))
        assertThrows(IllegalArgumentException::class.java) { format().decode(stored(null)) }
    }

    @Test
    fun stepsWithAGapOrFromTheCurrentVersionAreRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            VersionedFormat(Note.serializer(), 3, listOf(FormatUpgrade.unchanged(1)), VersionedFormat.Newer.ReadKnown, "note")
        }
        assertThrows(IllegalArgumentException::class.java) {
            VersionedFormat(Note.serializer(), 3, steps + FormatUpgrade.unchanged(3), VersionedFormat.Newer.ReadKnown, "note")
        }
    }

    /** Two families' steps from one version run as one, in family order, each on what it wrote. */
    @Test
    fun familiesStepsFromOneVersionRunAsOne() {
        val first = listOf(FormatUpgrade(from = 1) { file -> JsonObject(file - "body" + ("text" to (file["body"] ?: JsonPrimitive("")))) })
        val second = listOf(
            FormatUpgrade(from = 1) { file -> JsonObject(file + ("pinned" to JsonPrimitive(file["star"] != null)) - "star") },
            FormatUpgrade.unchanged(from = 2)
        )
        val combined = FormatUpgrade.combined(listOf(first, second))
        assertEquals(listOf(1, 2), combined.map { it.from })
        val format = VersionedFormat(Note.serializer(), current = 3, combined, VersionedFormat.Newer.ReadKnown, "note")
        assertEquals(Note("hi", pinned = true), format.decode(stored(1) { put("body", "hi"); put("star", 1) }))
    }

    @Test
    fun oneFamilysStepsCombinedAloneAreTheSameSteps() {
        assertEquals(steps, FormatUpgrade.combined(listOf(steps)))
    }
}
