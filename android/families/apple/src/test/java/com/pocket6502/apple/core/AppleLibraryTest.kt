package com.pocket6502.apple.core

import com.pocket6502.apple.core.AppleModel.Companion.APPLE_II_GROUP
import com.pocket6502.apple.core.AppleModel.Companion.IIGS_GROUP
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.Claim
import com.rainbowdev.pocket.library.FakeMediaFile
import com.rainbowdev.pocket.library.FileMachine
import com.rainbowdev.pocket.library.FileMachines
import com.rainbowdev.pocket.library.LibraryStore.KeptClaim
import com.rainbowdev.pocket.library.LibraryStore.Recognized
import com.rainbowdev.pocket.library.SnapshotCodec
import com.rainbowdev.pocket.library.StartFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pocket6502's library rules, and folders' disk checks as 0.9.0 kept them. */
class AppleLibraryTest {
    private val rules = AppleLibrary.rules
    private val snapshots = SnapshotCodec(AppleLibrary.snapshotUpgrades)

    @Test
    fun theCatalogsIigsGamesStartOnTheIigs() {
        assertEquals(IIGS_GROUP, rules.groupNamed("IIgs"))
        assertNull(rules.groupNamed("C64"))
        assertEquals(IIGS_GROUP, rules.group(IIGS_GROUP.id))
        assertEquals(APPLE_II_GROUP, rules.group(APPLE_II_GROUP.id))
        assertNull(rules.group("amiga"))
    }

    @Test
    fun onlyIigsGamesChooseARomNewestFirst() {
        val roms = AppleRoms.catalog
        assertEquals(listOf(IigsRom.ROM_03, IigsRom.ROM_01), roms.choicesFor(IIGS_GROUP))
        assertEquals(emptyList<IigsRom>(), roms.choicesFor(APPLE_II_GROUP))
        assertEquals(IigsRom.ROM_01, roms.choice(IIGS_GROUP, "01"))
        assertNull(roms.choice(IIGS_GROUP, "02"))
        assertNull("an Apple II game has no ROM choice", roms.choice(APPLE_II_GROUP, "01"))
    }

    @Test
    fun aRomChoicesFileIsItsCatalogSpecs() {
        assertEquals("AppleIIgs_ROM03.rom", AppleRoms.catalog.filesOf(IigsRom.ROM_03, AppleModel.IIGS).single())
        assertEquals("AppleIIgs_ROM01.rom", AppleRoms.catalog.filesOf(IigsRom.ROM_01, AppleModel.IIGS).single())
    }

    /** Every Apple disk is recognised as the II's or the IIgs's ([IigsDisk.claim]). */
    @Test
    fun aDiskIsRecognisedAsTheIIsOrTheIigss() {
        assertEquals(listOf(Claim(IIGS_GROUP, Certainty.BY_SHAPE)), rules.recognize(FakeMediaFile("Arkanoid.po", size = 819_200L)))
        assertEquals(listOf(Claim(APPLE_II_GROUP, Certainty.BY_SHAPE)), rules.recognize(FakeMediaFile("Karateka.dsk", size = 143_360L)))
    }

    @Test
    fun aBackwards2mgCantStartAndSaysWhy() {
        fun start(magic: String) = { (magic.toByteArray() + ByteArray(60)).inputStream() }
        assertTrue(rules.startProblem("DOTW.2mg", start("GMI2"))!!.contains("header is written backwards"))
        assertNull(rules.startProblem("Fixed.2mg", start("2IMG")))
        assertNull("only a .2mg has a header", rules.startProblem("Odd.po", start("GMI2")))
        assertNull("one that can't be read has no problem to tell", rules.startProblem("Gone.2mg") { throw java.io.IOException() })
    }

    @Test
    fun startAProgramRunsDos33Files() {
        val programs = AppleLibrary.programs
        assertEquals("Applesoft BASIC", programs.typeLabel(FileType("A")))
        assertNull(programs.startNote(FileType("B")))
        assertTrue(programs.startNote(FileType("I"))!!.startsWith("Integer BASIC"))
        assertFalse(programs.canStart(FileType("S")))
        assertEquals(AppleStart.Requested(AutoStart.Target("OIL BARON", 'A', "Oil Baron")), programs.start(StartFile("atom.dsk", "OIL BARON", FileType("A")), "Oil Baron"))
    }

    @Test
    fun aFolderSavedBy090KeepsItsChecks() {
        val old = """{"files":[{"n":"GS Disk.hdv","id":"1","s":33553920},{"n":"Total Replay.hdv","id":"2","s":33553920}],
            "folders":[],"folderModified":5,"builtAt":6,
            "iigsChecks":{"GS Disk.hdv":{"s":33553920,"iigs":true},"Total Replay.hdv":{"s":33553920,"iigs":false}}}"""
        val snapshot = snapshots.decode(old).snapshot
        assertEquals(
            "its IIgs check is the IIgs's claim; Total Replay's found nothing, so it's looked at again",
            mapOf("GS Disk.hdv" to Recognized(33_553_920L, listOf(KeptClaim(IIGS_GROUP.id, Certainty.BY_SIGNATURE)))),
            snapshot.recognitions
        )
        val apples = listOf(APPLE_II_GROUP, IIGS_GROUP)
        val machines = FileMachines(listOf(FileMachines.Family(rules, AppleModel.CATALOG)))
        assertEquals(FileMachine.Known(IIGS_GROUP, Certainty.BY_SIGNATURE, apples), snapshot.folderFiles(machines, rules).machines["GS Disk.hdv"])

        val written = snapshots.encode("key", snapshot)
        assertFalse("iigsChecks" in Json.parseToJsonElement(written).jsonObject)
        assertEquals(SnapshotCodec.FolderSnapshot("key", snapshot), snapshots.decode(written))
    }

    @Test
    fun aCheckKeptTheNewWayWinsOverAnOldOne() {
        val both = """{"files":[{"n":"A.hdv","id":"1","s":10}],"folders":[],
            "iigsChecks":{"A.hdv":{"s":10,"iigs":true}},"groupChecks":{"A.hdv":{"s":10}}}"""
        assertEquals("the new way's found nothing: looked at again", emptyMap<String, Recognized>(), snapshots.decode(both).snapshot.recognitions)
    }
}
