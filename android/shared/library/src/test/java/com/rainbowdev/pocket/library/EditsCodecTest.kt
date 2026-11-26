package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.FakeDiskFolder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The library edits file: every version read, a newer app's file never written over. */
class EditsCodecTest {
    private val codec = EditsCodec(ORB_MACHINE_READERS)
    private fun read(text: String) = codec.decode(text)
    private fun versionOf(text: String) = Json.parseToJsonElement(text).jsonObject.getValue("schemaVersion").jsonPrimitive.int

    /** Edits holding [cards]' choices. */
    private fun edits(vararg cards: Pair<String, CardChoices>) = LibraryEdits(choices = mapOf(*cards))

    /** [choose]'s choice of each card that has one: what the file keeps as one map. */
    private fun <T : Any> LibraryEdits.byCard(choose: (CardChoices) -> T?): Map<String, T> =
        choices.mapNotNull { (id, c) -> choose(c)?.let { id to it } }.toMap()

    @Test
    fun writesTheCurrentVersion() {
        val text = codec.encode(edits("g" to CardChoices(programs = listOf("A", "B"))))
        assertEquals(EditsCodec.CURRENT_VERSION, versionOf(text))
        assertEquals(mapOf("g" to listOf("A", "B")), read(text).byCard { it.programs })
    }

    /** As LibraryStore writes it (as org.json did, plus `models`, `downloads` and `machines`): read, and written back key for key. */
    @Test
    fun aFileIsWrittenBackAsItWasWritten() {
        val before = """{"schemaVersion":2,"moves":{"x.dsk":"g"},"asDisk":{},"renames":{"g":"G"},"cards":{},"downloads":{"a.dsk":"local:/d","b.dsk":"local:/d"},
            "boots":{"g":"atom.dsk"},"roms":{"g":"01"},"models":{"g":84},"machines":{},"titles":{"g":["Oil Baron","Joust"]},
            "starts":{"g":{"Oil Baron":{"disk":"atom.dsk","file":"OIL BARON","type":"A"}}}}"""
        assertEquals(Json.parseToJsonElement(before), Json.parseToJsonElement(codec.encode(read(before))))
    }

    /** Which download each file came in: kept, and a file from before it has none. */
    @Test
    fun aDownloadsFilesRoundTripAndAnOlderFileHasNone() {
        val edits = LibraryEdits().withDownload(DownloadSaved(DiskPlace.root(FakeDiskFolder()), listOf("Gold 16K.dsk", "Gold 32K.dsk")), "local:/gold")
        assertEquals(mapOf("gold 16k.dsk" to "local:/gold", "gold 32k.dsk" to "local:/gold"), read(codec.encode(edits)).downloads)
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2,"moves":{}}""").downloads)
    }

    /** 0.6.0 wrote no version and no titles: read as before. */
    @Test
    fun readsAnUnversionedFile() {
        val old = """{"moves":{"x.dsk":"g"},"asDisk":{},"renames":{"g":"G"},"cards":{}}"""
        assertTrue(codec.mayWriteOver(old))
        val e = read(old)
        assertEquals(mapOf("x.dsk" to "g"), e.moves)
        assertEquals(mapOf("g" to "G"), e.byCard { it.name })
        assertEquals(emptyMap<String, List<String>>(), e.byCard { it.programs })
    }

    /** A newer app's file: what this app knows is read, the rest ignored. */
    @Test
    fun readsANewerFileBestEffort() {
        val newer = """{"schemaVersion":99,"renames":{"g":"G"},"somethingNew":{"a":1}}"""
        assertFalse("a newer app's file is never written over", codec.mayWriteOver(newer))
        assertEquals(mapOf("g" to "G"), read(newer).byCard { it.name })
    }

    @Test
    fun titlesAreKeptWithinTheLimits() {
        val long = "x".repeat(200)
        val many = (1..100).map { "Game $it" }
        val e = read(
            codec.encode(edits("a" to CardChoices(programs = listOf(" $long ", "", "Joust", "joust")), "b" to CardChoices(programs = many)))
        )
        assertEquals(listOf("x".repeat(LibraryEdits.MAX_TITLE_CHARS), "Joust"), e.of("a").programs)
        assertEquals(LibraryEdits.MAX_PROGRAMS, e.of("b").programs!!.size)
    }

    /** Schema 2: START A PROGRAM's files, by card and program; bad entries are dropped. */
    @Test
    fun startsRoundTrip() {
        val starts = mapOf("g" to mapOf("Oil Baron" to StartFile("atom.dsk", "OIL BARON", FileType("A"))))
        val text = codec.encode(LibraryEdits(choices = starts.mapValues { CardChoices(starts = it.value) }))
        assertEquals(2, versionOf(text))
        assertEquals(starts, read(text).byCard { it.starts.ifEmpty { null } })
        val bad = """{"schemaVersion":2,"starts":{"g":{"A":{"disk":"x.dsk","file":"A","type":"S"},
            "B":{"disk":"","file":"B","type":"A"},"C":{"disk":"X.DSK","file":"C","type":"B"}}}}"""
        assertEquals(mapOf("g" to mapOf("C" to StartFile("x.dsk", "C", FileType("B")))), read(bad).byCard { it.starts.ifEmpty { null } })
    }

    /** A disk system's type is kept whole: the Grand's PRG isn't cut to its first letter. */
    @Test
    fun aStartsTypeIsKeptWhole() {
        val starts = mapOf("g" to mapOf("Jumpman" to StartFile("jumpman.gdk", "JUMPMAN", FileType("PRG"))))
        assertEquals(starts, read(codec.encode(LibraryEdits(choices = starts.mapValues { CardChoices(starts = it.value) }))).byCard { it.starts.ifEmpty { null } })
    }

    /** Each start is checked by its disk's reader: its types and its longest name. */
    @Test
    fun eachStartIsReadByItsDisksReader() {
        val text = """{"schemaVersion":2,"starts":{"g":{
            "Orb":{"disk":"a.dsk","file":"OIL BARON","type":"A"},
            "Grand":{"disk":"b.gdk","file":"A NAME LONGER THAN SIXTEEN","type":"PRG"},
            "PRG on an Orb disk":{"disk":"a.dsk","file":"X","type":"PRG"},
            "A on a Grand disk":{"disk":"b.gdk","file":"X","type":"A"},
            "No reader":{"disk":"c.hdv","file":"X","type":"A"}}}}"""
        assertEquals(
            mapOf("g" to mapOf(
                "Orb" to StartFile("a.dsk", "OIL BARON", FileType("A")),
                "Grand" to StartFile("b.gdk", "A NAME LONGER TH", FileType("PRG"))
            )),
            read(text).byCard { it.starts.ifEmpty { null } }
        )
    }

    /** A version 1 file has no starts. */
    @Test
    fun readsAVersion1File() {
        val v1 = """{"schemaVersion":1,"titles":{"g":["A","B"]}}"""
        assertEquals(emptyMap<String, Map<String, StartFile>>(), read(v1).byCard { it.starts.ifEmpty { null } })
    }

    /** BOOT's remembered disk: kept lower case; a file without it has none. */
    @Test
    fun bootsRoundTrip() {
        val text = codec.encode(edits("g" to CardChoices(boot = "disk a.dsk")))
        assertEquals(mapOf("g" to "disk a.dsk"), read(text).byCard { it.boot })
        assertEquals(mapOf("g" to "disk a.dsk"),
            read("""{"schemaVersion":2,"boots":{"g":"Disk A.DSK","h":""}}""").byCard { it.boot })
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2}""").byCard { it.boot })
    }

    /** A game's model: saved as its stored id, with no new version; an older file has none. */
    @Test
    fun modelsRoundTripAndAnOlderFileHasNone() {
        val text = codec.encode(edits("g" to CardChoices(model = 84)))
        assertEquals(mapOf("g" to 84), read(text).byCard { it.model })
        assertEquals("the same version: older apps ignore the key", 2, versionOf(text))
        assertEquals(emptyMap<String, Int>(), read("""{"schemaVersion":2,"roms":{"g":"03"}}""").byCard { it.model })
    }

    /** A game's MACHINE: saved as its group's id, with no new version; an older file has none. */
    @Test
    fun machinesRoundTripAndAnOlderFileHasNone() {
        val text = codec.encode(edits("g" to CardChoices(machine = "orb_grand")))
        assertEquals(mapOf("g" to "orb_grand"), read(text).byCard { it.machine })
        assertEquals("the same version: older apps ignore the key", 2, versionOf(text))
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2,"models":{"g":84}}""").byCard { it.machine })
    }

    /** A game's ROM: saved as its label, and one this version doesn't know is kept (it's AUTO on the card). */
    @Test
    fun romsRoundTrip() {
        val text = codec.encode(edits("g" to CardChoices(rom = "01")))
        assertEquals(mapOf("g" to "01"), read(text).byCard { it.rom })
        assertEquals(mapOf("g" to "03", "h" to "02"),
            read("""{"schemaVersion":2,"roms":{"g":"03","h":"02"}}""").byCard { it.rom })
        assertEquals(emptyMap<String, String>(), read("""{"schemaVersion":2}""").byCard { it.rom })
    }
}
