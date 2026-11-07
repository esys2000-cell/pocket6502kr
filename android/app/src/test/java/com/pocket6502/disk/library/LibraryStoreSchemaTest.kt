package com.pocket6502.disk.library

import com.pocket6502.roms.IigsRom
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStoreSchemaTest {

    @Test
    fun writesTheCurrentVersion() {
        val text = LibraryStore.editsToJson(LibraryEdits(programs = mapOf("g" to listOf("A", "B"))))
        assertEquals(LibraryStore.EDITS_SCHEMA_VERSION, JSONObject(text).getInt("schemaVersion"))
        assertEquals(mapOf("g" to listOf("A", "B")), LibraryStore.editsFromJson(text).programs)
    }

    /** 0.6.0 wrote no version and no titles: read as before. */
    @Test
    fun readsAnUnversionedFile() {
        val old = """{"moves":{"x.dsk":"g"},"asDisk":{},"renames":{"g":"G"},"cards":{}}"""
        assertEquals(0, LibraryStore.schemaVersion(old))
        val e = LibraryStore.editsFromJson(old)
        assertEquals(mapOf("x.dsk" to "g"), e.moves)
        assertEquals(mapOf("g" to "G"), e.renames)
        assertEquals(emptyMap<String, List<String>>(), e.programs)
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
            LibraryStore.editsToJson(LibraryEdits(programs = mapOf("a" to listOf(" $long ", "", "Joust", "joust"), "b" to many)))
        )
        assertEquals(listOf("x".repeat(LibraryEdits.MAX_TITLE_CHARS), "Joust"), e.programs["a"])
        assertEquals(LibraryEdits.MAX_PROGRAMS, e.programs["b"]!!.size)
    }

    /** Schema 2: START A PROGRAM's files, by card and program; bad entries are dropped. */
    @Test
    fun startsRoundTrip() {
        val starts = mapOf("g" to mapOf("Oil Baron" to StartFile("atom.dsk", "OIL BARON", 'A')))
        val text = LibraryStore.editsToJson(LibraryEdits(starts = starts))
        assertEquals(2, LibraryStore.schemaVersion(text))
        assertEquals(starts, LibraryStore.editsFromJson(text).starts)
        val bad = """{"schemaVersion":2,"starts":{"g":{"A":{"disk":"x.dsk","file":"A","type":"S"},
            "B":{"disk":"","file":"B","type":"A"},"C":{"disk":"X.DSK","file":"C","type":"B"}}}}"""
        assertEquals(mapOf("g" to mapOf("C" to StartFile("x.dsk", "C", 'B'))), LibraryStore.editsFromJson(bad).starts)
    }

    /** A version 1 file has no starts. */
    @Test
    fun readsAVersion1File() {
        val v1 = """{"schemaVersion":1,"titles":{"g":["A","B"]}}"""
        assertEquals(emptyMap<String, Map<String, StartFile>>(), LibraryStore.editsFromJson(v1).starts)
    }

    /** BOOT's remembered disk: kept lower case; a file without it has none. */
    @Test
    fun bootsRoundTrip() {
        val text = LibraryStore.editsToJson(LibraryEdits(boots = mapOf("g" to "disk a.dsk")))
        assertEquals(mapOf("g" to "disk a.dsk"), LibraryStore.editsFromJson(text).boots)
        assertEquals(mapOf("g" to "disk a.dsk"),
            LibraryStore.editsFromJson("""{"schemaVersion":2,"boots":{"g":"Disk A.DSK","h":""}}""").boots)
        assertEquals(emptyMap<String, String>(), LibraryStore.editsFromJson("""{"schemaVersion":2}""").boots)
    }

    /** A IIgs game's ROM: saved as its label; one this version doesn't know reads as AUTO. */
    @Test
    fun romsRoundTrip() {
        val text = LibraryStore.editsToJson(LibraryEdits(roms = mapOf("g" to IigsRom.ROM_01)))
        assertEquals(mapOf("g" to IigsRom.ROM_01), LibraryStore.editsFromJson(text).roms)
        assertEquals(mapOf("g" to IigsRom.ROM_03),
            LibraryStore.editsFromJson("""{"schemaVersion":2,"roms":{"g":"03","h":"02"}}""").roms)
        assertEquals(emptyMap<String, IigsRom>(), LibraryStore.editsFromJson("""{"schemaVersion":2}""").roms)
    }
}
