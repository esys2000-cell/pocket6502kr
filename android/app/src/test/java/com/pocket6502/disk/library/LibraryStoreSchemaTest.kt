package com.pocket6502.disk.library

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStoreSchemaTest {

    @Test
    fun writesTheCurrentVersion() {
        val text = LibraryStore.editsToJson(LibraryEdits(titles = mapOf("g" to listOf("A", "B"))))
        assertEquals(LibraryStore.EDITS_SCHEMA_VERSION, JSONObject(text).getInt("schemaVersion"))
        assertEquals(mapOf("g" to listOf("A", "B")), LibraryStore.editsFromJson(text).titles)
    }

    /** 0.6.0 wrote no version and no titles: read as before. */
    @Test
    fun readsAnUnversionedFile() {
        val old = """{"moves":{"x.dsk":"g"},"asDisk":{},"renames":{"g":"G"},"cards":{}}"""
        assertEquals(0, LibraryStore.schemaVersion(old))
        val e = LibraryStore.editsFromJson(old)
        assertEquals(mapOf("x.dsk" to "g"), e.moves)
        assertEquals(mapOf("g" to "G"), e.renames)
        assertEquals(emptyMap<String, List<String>>(), e.titles)
    }

    /** A newer app's file: what this app knows is read, the rest ignored. */
    @Test
    fun readsANewerFileBestEffort() {
        val newer = """{"schemaVersion":99,"renames":{"g":"G"},"somethingNew":{"a":1}}"""
        assertEquals(99, LibraryStore.schemaVersion(newer))
        assertEquals(mapOf("g" to "G"), LibraryStore.editsFromJson(newer).renames)
    }

    @Test
    fun titlesAreKeptWithinTheLimits() {
        val long = "x".repeat(200)
        val many = (1..100).map { "Game $it" }
        val e = LibraryStore.editsFromJson(
            LibraryStore.editsToJson(LibraryEdits(titles = mapOf("a" to listOf(" $long ", "", "Joust", "joust"), "b" to many)))
        )
        assertEquals(listOf("x".repeat(LibraryEdits.MAX_TITLE_CHARS), "Joust"), e.titles["a"])
        assertEquals(LibraryEdits.MAX_TITLES, e.titles["b"]!!.size)
    }
}
