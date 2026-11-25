package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which machine a file is for ([FileMachines]), with the Orb and the Kit:
 * both take a `.crt`, so a cartridge is recognised; every Orb disk is the
 * Mark's or the Grand's, whose drives are the same, as the Apple II's and
 * the IIgs's are.
 */
class FileMachinesTest {

    /** The Orb knows its cartridges by a signature, and its Grand disks by their size. */
    private val orb = object : GameRules by ORB_GAMES {
        override fun recognize(file: MediaFile): List<Claim> = when {
            file.disk.endsWith(".crt") ->
                if (file.read(0, 4)?.contentEquals(ORB_SIGNATURE) == true) listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SIGNATURE))
                else listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_EXTENSION))
            file.size == GRAND_DISK -> listOf(Claim(OrbModel.GRAND_GROUP, Certainty.BY_SHAPE))
            else -> listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE))
        }
    }

    /** The Kit knows its cartridges by their size alone; one of another size isn't its. */
    private val kit = object : GameRules by KIT_GAMES {
        override fun recognize(file: MediaFile): List<Claim> =
            if (file.size == KIT_CARTRIDGE) listOf(Claim(KitModel.GROUP, Certainty.BY_SHAPE)) else emptyList()
    }

    private val machines = FileMachines(listOf(FileMachines.Family(orb, OrbModel.CATALOG), FileMachines.Family(kit, KitModel.CATALOG)))

    private val crtCandidates = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP, KitModel.GROUP)

    @Test
    fun aFilesCandidatesAreTheMachinesWhoseDrivesStartIt() {
        assertEquals(crtCandidates, machines.candidates("Gems.crt"))
        assertEquals(listOf(KitModel.GROUP), machines.candidates("Blocks.kit"))
        assertEquals("the Mark's and the Grand's drives are the same", listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP), machines.candidates("Lode.dsk"))
        assertEquals("no drive takes it", emptyList<Any>(), machines.candidates("notes.txt"))
    }

    @Test
    fun aFileOneMachineTakesIsItsWithoutBeingRecognised() {
        assertEquals(false, machines.needsLook("Blocks.kit"))
        assertEquals(
            FileMachine.Known(KitModel.GROUP, Certainty.BY_EXTENSION, listOf(KitModel.GROUP)),
            weigh("Blocks.kit", claims = null)
        )
    }

    @Test
    fun aSignatureBeatsAShape() {
        val file = FakeMediaFile("Gems.crt", ORB_SIGNATURE + ByteArray(KIT_CARTRIDGE.toInt() - 4))
        val claims = machines.recognize(file)
        assertEquals(setOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SIGNATURE), Claim(KitModel.GROUP, Certainty.BY_SHAPE)), claims.toSet())
        assertEquals(FileMachine.Known(OrbModel.MARK_GROUP, Certainty.BY_SIGNATURE, crtCandidates), weigh("Gems.crt", claims))
    }

    @Test
    fun aShapeBeatsAnExtension() {
        val claims = machines.recognize(FakeMediaFile("Blocks.crt", ByteArray(KIT_CARTRIDGE.toInt())))
        assertEquals(FileMachine.Known(KitModel.GROUP, Certainty.BY_SHAPE, crtCandidates), weigh("Blocks.crt", claims))
    }

    /** A family that knows from the size alone never opens the file. */
    @Test
    fun aFileIsReadOnlyWhenAFamilyAsksForItsBytes() {
        val disk = FakeMediaFile("Grand Game.dsk", size = GRAND_DISK)
        assertEquals(listOf(Claim(OrbModel.GRAND_GROUP, Certainty.BY_SHAPE)), machines.recognize(disk))
        assertEquals("the Orb knew from its size", 0, disk.reads)
    }

    /** A family is asked only for what its machines could be; the Kit isn't asked about a disk. */
    @Test
    fun onlyTheFamiliesAFileCouldBeForAreAsked() {
        var kitAsked = false
        val counting = object : GameRules by kit {
            override fun recognize(file: MediaFile): List<Claim> = kit.recognize(file).also { kitAsked = true }
        }
        FileMachines(listOf(FileMachines.Family(orb, OrbModel.CATALOG), FileMachines.Family(counting, KitModel.CATALOG)))
            .recognize(FakeMediaFile("Lode.dsk", size = 1_000))
        assertEquals(false, kitAsked)
    }

    /** Two claims as sure as each other: unknown, the app doesn't guess (MR-c); likely, the folder's most. */
    @Test
    fun aTieIsUnknownWithTheFoldersMostAsLikely() {
        val tie = listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE), Claim(KitModel.GROUP, Certainty.BY_SHAPE))
        val looked = listOf(
            FileMachines.Looked("Tied.crt", "Tied.crt", tie),
            FileMachines.Looked("A.kit", "A.kit", null),
            FileMachines.Looked("B.kit", "B.kit", null),
            FileMachines.Looked("Lode.dsk", "Lode.dsk", listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE)))
        )
        assertEquals(
            "BOOT asks between the tied machines; the Kit has two of the folder's other files, the Mark one",
            FileMachine.Unknown(crtCandidates, tied = listOf(OrbModel.MARK_GROUP, KitModel.GROUP), likely = KitModel.GROUP),
            machines.machines(looked).getValue("Tied.crt")
        )
    }

    @Test
    fun aTieInTheFolderTooHasNoLikelyOne() {
        val tie = listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE), Claim(KitModel.GROUP, Certainty.BY_SHAPE))
        val looked = listOf(
            FileMachines.Looked("Tied.crt", "Tied.crt", tie),
            FileMachines.Looked("A.kit", "A.kit", null),
            FileMachines.Looked("Lode.dsk", "Lode.dsk", listOf(Claim(OrbModel.MARK_GROUP, Certainty.BY_SHAPE)))
        )
        assertEquals(null, (machines.machines(looked).getValue("Tied.crt") as FileMachine.Unknown).likely)
    }

    /** No family claims it: unknown among all its candidates, BOOT asks. */
    @Test
    fun aFileNobodyClaimsIsUnknownAmongAllItsCandidates() {
        assertEquals(FileMachine.Unknown(crtCandidates, tied = crtCandidates, likely = null), weigh("Odd.crt", claims = emptyList()))
    }

    /** Not looked at yet (a folder listed by an older version): the first family's, as before files were recognised. */
    @Test
    fun aFileNotLookedAtIsTheFirstFamilysAsBefore() {
        assertEquals(FileMachine.NotLooked(OrbModel.MARK_GROUP, crtCandidates), weigh("Gems.crt", claims = null))
        assertEquals("a zip not read", FileMachine.NotLooked(OrbModel.MARK_GROUP, emptyList()),
            machines.machines(listOf(FileMachines.Looked("Gems.zip", disk = null, claims = null))).getValue("Gems.zip"))
    }

    /** A claim for a machine that doesn't take the file is no claim. */
    @Test
    fun aClaimOffTheCandidatesIsIgnored() {
        val wrong = object : GameRules by orb {
            override fun recognize(file: MediaFile) = listOf(Claim(KitModel.GROUP, Certainty.BY_SIGNATURE))
        }
        val files = FileMachines(listOf(FileMachines.Family(wrong, OrbModel.CATALOG), FileMachines.Family(kit, KitModel.CATALOG)))
        assertEquals("the Kit takes no .dsk", emptyList<Claim>(), files.recognize(FakeMediaFile("Lode.dsk", size = 1)))
    }

    private fun weigh(name: String, claims: List<Claim>?): FileMachine =
        machines.machines(listOf(FileMachines.Looked(name, name, claims))).getValue(name)

    private companion object {
        val ORB_SIGNATURE = "ORB!".toByteArray()
        const val KIT_CARTRIDGE = 16_384L
        const val GRAND_DISK = 819_200L
    }
}
