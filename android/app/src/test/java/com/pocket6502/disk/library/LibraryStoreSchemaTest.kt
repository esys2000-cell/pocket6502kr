package com.pocket6502.disk.library

import com.pocket6502.core.AppleLibrary
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryStoreSchemaTest {
    private fun read(text: String) = LibraryStore.editsFromJson(text, AppleLibrary.programs)

    @Test
    fun writesTheCurrentVersion() {
        val text = LibraryStore.editsToJson(LibraryEdits(programs = mapOf("g" to listOf("A", "B"))))
        assertEquals(LibraryStore.EDITS_SCHEMA_VERSION, JSONObject(text).getInt("schemaVersion"))
        assertEquals(mapOf("g" to listOf("A", "B")), read(text).programs)
    }

    /** 0.6.0 wrote no version and no titles: read as before. */
    @Test
    fun readsAnUnversionedFile() {
        val old = """{"moves":{"x.dsk":"g"},"asDisk":{},"renames":{"g":"G"},"cards":{}}"""
        assertEquals(0, LibraryStore.schemaVersion(old))
        val e = read(old)
        assertEquals(mapOf("x.dsk" to "g"), e.moves)
        assertEquals(mapOf("g" to "G"), e.renames)
        assertEquals(emptyMap<String, List<String>>(), e.programs)
    }

    /** A newer app's file: what this app knows is read, the rest ignored. */
    @Test
    fun readsANewerFileBestEffort() {
        val newer = """{"schemaVersion":99,"renames":{"g":"G"},"somethingNew":{"a":1}}"""
        assertEquals(99, LibraryStore.schemaVersion(newer))
        assertEquals(mapOf("g" to "G"), read(newer).renames)
    }

    @Test
    fun titlesAreKeptWithinTheLimits() {
        val long = "x".repeat(200)
        val many = (1..100).map { "Game $it" }
        val e = read(
            LibraryStore.editsToJson(LibraryEdits(programs = mapOf("a" to listOf(" $long ", "", "Joust", "joust"), "b" to many)))
        )
        assertEquals(listOf("x".repeat(LibraryEdits.MAX_TITLE_CHARS), "Joust"), e.programs["a"])
        assertEquals(LibraryEdits.MAX_PROGRAMS, e.programs["b"]!!.size)
    }

    /** Schema 2: START A PROGRAM's files, by card and program; bad entries are dropped. */
    @Test
    fun startsRoundTrip() {
        val starts = mapOf("g" to mapOf("Oil Baron" to StartFile("atom.dsk", "OIL BARON", FileType("A"))))
        val text = LibraryStore.editsToJson(LibraryEdits(starts = starts))
        assertEquals(2, LibraryStore.schemaVersion(text))
        assertEquals(starts, read(text).starts)
        val bad = """{"schemaVersion":2,"starts":{"g":{"A":{"disk":"x.dsk","file":"A","type":"S"},
            "B":{"disk":"","file":"B","type":"A"},"C":{"disk":"X.DSK","file":"C","type":"B"}}}}"""
        assertEquals(mapOf("g" to mapOf("C" to StartFile("x.dsk", "C", FileType("B")))), read(bad).starts)
    }

    /** A family's type is kept whole: a C64's PRG isn't cut to its first letter. */
    @Test
    fun aStartsTypeIsKeptWhole() {
        val c64 = object : ProgramReader by AppleLibrary.programs {
            override fun canStart(type: FileType) = type == FileType("PRG")
        }
        val starts = mapOf("g" to mapOf("Jumpman" to StartFile("jumpman.d64", "JUMPMAN", FileType("PRG"))))
        assertEquals(starts, LibraryStore.editsFromJson(LibraryStore.editsToJson(LibraryEdits(starts = starts)), c64).starts)
    }

    /** A version 1 file has no starts. */
    @Test
    fun readsAVersion1File() {
        val v1 = """{"schemaVersion":1,"titles":{"g":["A","B"]}}"""
        assertEquals(emptyMap<String, Map<String, StartFile>>(), read(v1).starts)
    }

    /** BOOT's remembered disk: kept lower case; a file without it has none. */
    @Test
    fun bootsRoundTrip() {
        val text = LibraryStore.editsToJson(LibraryEdits(boots = mapOf("g" to "disk a.dsk")))
        assertEquals(mapOf("g" to "disk a.dsk"), read(text).boots)
        assertEquals(mapOf("g" to "disk a.dsk"),
            read("""{"schemaVersion":2,"boots":{"g":"Disk A.DSK","h":""}}""").boots)
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2}""").boots)
    }

    /** A game's ROM: saved as its label, and one this version doesn't know is kept (it's AUTO on the card). */
    @Test
    fun romsRoundTrip() {
        val text = LibraryStore.editsToJson(LibraryEdits(roms = mapOf("g" to "01")))
        assertEquals(mapOf("g" to "01"), read(text).roms)
        assertEquals(mapOf("g" to "03", "h" to "02"),
            read("""{"schemaVersion":2,"roms":{"g":"03","h":"02"}}""").roms)
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2}""").roms)
    }
}
