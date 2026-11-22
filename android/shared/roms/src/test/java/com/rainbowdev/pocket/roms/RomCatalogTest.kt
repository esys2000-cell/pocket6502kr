package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.RomChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RomCatalogTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun validationDistinguishesSizeAndHashFailures() {
        val file = temporaryFolder.newFile("fixture.rom")
        file.writeText("abc")
        val matchingSpec = RomSpec(
            canonicalName = file.name,
            size = 3,
            sha256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            models = setOf(OrbModel.MARK_III),
            usage = "FIXTURE",
            kind = RomKind.MACHINE
        )

        assertEquals(RomValidationState.VALID, RomCatalog.validate(file, matchingSpec))
        assertEquals(
            RomValidationState.INVALID_SIZE,
            RomCatalog.validate(file, matchingSpec.copy(size = 4))
        )
        assertEquals(
            RomValidationState.INVALID_HASH,
            RomCatalog.validate(file, matchingSpec.copy(sha256 = "00"))
        )
    }

    /** A machine ROM for [model], optional ([RomNeed.Optional]) or not. */
    private fun machineRom(name: String, model: OrbModel, need: RomNeed = RomNeed.Required) = RomSpec(
        canonicalName = name, size = 3, sha256 = "00", models = setOf(model), usage = "FIXTURE", kind = RomKind.MACHINE, need = need
    )

    @Test
    fun anOptionalRomIsNeverNeededSoItsModelIsReadyWithout() {
        val optional = machineRom("own-os.rom", OrbModel.MARK_III, RomNeed.Optional("FREE OS"))
        val catalog = RomCatalog(listOf(optional))
        assertEquals(emptyList<RomSpec>(), catalog.requiredFor(OrbModel.MARK_III, withMedia = emptySet()))
        assertTrue(catalog.readyFor(OrbModel.MARK_III, listOf(RomStatus(optional, RomValidationState.MISSING)), bundledBuild = false))
    }

    @Test
    fun aModelsRomsComeFromItsEngineUntilThePlayerHasOne() {
        val optional = machineRom("own-os.rom", OrbModel.MARK_III, RomNeed.Optional("FREE OS"))
        val needed = machineRom("needed.rom", OrbModel.MARK_I)
        val catalog = RomCatalog(listOf(optional, needed))
        val without = listOf(RomStatus(optional, RomValidationState.MISSING), RomStatus(needed, RomValidationState.MISSING))
        assertEquals(RomOrigin.BUILT_IN, catalog.originOf(OrbModel.MARK_III, without))
        val withItsOwn = listOf(RomStatus(optional, RomValidationState.VALID))
        assertEquals(RomOrigin.USER_SUPPLIED, catalog.originOf(OrbModel.MARK_III, withItsOwn))
        assertEquals("a wrong copy isn't used", RomOrigin.BUILT_IN,
            catalog.originOf(OrbModel.MARK_III, listOf(RomStatus(optional, RomValidationState.INVALID_HASH))))
        assertEquals("a model that needs one is the player's, there or not", RomOrigin.USER_SUPPLIED, catalog.originOf(OrbModel.MARK_I, without))
    }

    @Test
    fun anOptionalRomThatIsntThereIsUsableAndSaysWhatRunsInstead() {
        val optional = machineRom("own-os.rom", OrbModel.MARK_III, RomNeed.Optional("FREE OS"))
        val missing = RomStatus(optional, RomValidationState.MISSING)
        assertEquals("FREE OS", missing.standingIn)
        assertTrue(missing.usable(bundledBuild = false))
        val wrong = RomStatus(optional, RomValidationState.INVALID_HASH)
        assertEquals("a wrong copy is shown as wrong", null, wrong.standingIn)
        assertFalse("the player put it there to be used", wrong.usable(bundledBuild = false))
        val needed = RomStatus(machineRom("needed.rom", OrbModel.MARK_I), RomValidationState.MISSING)
        assertEquals(null, needed.standingIn)
        assertFalse(needed.usable(bundledBuild = false))
    }

    @Test
    fun aBundledBuildStillReadsTheFolderForAModelsOptionalRoms() {
        val optional = machineRom("own-os.rom", OrbModel.MARK_III, RomNeed.Optional("FREE OS"))
        val bundled = machineRom("bundled.rom", OrbModel.MARK_I).copy(bundled = true)
        val catalog = RomCatalog(listOf(optional, bundled))
        assertFalse("its own OS can only come from the folder", catalog.allBuiltIn(OrbModel.MARK_III, emptySet(), bundledBuild = true))
        assertTrue(catalog.allBuiltIn(OrbModel.MARK_I, emptySet(), bundledBuild = true))
    }

    @Test
    fun aGroupsRomChoicesAndTheirFilesAreTheCatalogs() {
        val a = machineRom("grand-a.rom", OrbModel.GRAND).copy(choice = OrbRom.ROM_A)
        val b = machineRom("grand-b.rom", OrbModel.GRAND).copy(choice = OrbRom.ROM_B)
        val catalog = RomCatalog(listOf(a, b, machineRom("mark.rom", OrbModel.MARK_I)))
        assertEquals("in the catalog's order, AUTO's", listOf(OrbRom.ROM_A, OrbRom.ROM_B), catalog.choicesFor(OrbModel.GRAND_GROUP))
        assertEquals(emptyList<OrbRom>(), catalog.choicesFor(OrbModel.MARK_GROUP))
        assertEquals(listOf("grand-b.rom"), catalog.filesOf(OrbRom.ROM_B, OrbModel.GRAND))
        assertEquals(OrbRom.ROM_B, catalog.choice(OrbModel.GRAND_GROUP, OrbRom.ROM_B.label))
        assertNull("a Mark game has no ROM choice", catalog.choice(OrbModel.MARK_GROUP, OrbRom.ROM_B.label))
    }

    /** A model's own OS, two revisions, either enough; or the free one built into its engine. */
    private object OwnOs : RomChoice {
        override val group = "os"
        override val label = "OWN"
        override val title = "its own OS"
    }
    private object FreeOs : RomChoice {
        override val group = "os"
        override val label = "FREE OS"
        override val title = "the free OS, built in"
    }
    private val ownOsRev1 = machineRom("own-os-1.rom", OrbModel.MARK_III, RomNeed.Optional(FreeOs)).copy(choice = OwnOs)
    private val ownOsRev2 = machineRom("own-os-2.rom", OrbModel.MARK_III, RomNeed.Optional(FreeOs)).copy(choice = OwnOs)
    private val osCatalog = RomCatalog(listOf(ownOsRev1, ownOsRev2))

    @Test
    fun aStandInAGameCanChooseComesAfterTheFilesAndIsAlwaysThere() {
        assertEquals("the files' choice, then the stand-in: AUTO's order", listOf(OwnOs, FreeOs), osCatalog.choicesFor(OrbModel.MARK_III))
        assertEquals(listOf(OwnOs, FreeOs), osCatalog.choicesFor(OrbModel.MARK_III.group))
        assertEquals("either revision gives the model its own OS", listOf("own-os-1.rom", "own-os-2.rom"), osCatalog.filesOf(OwnOs, OrbModel.MARK_III))
        assertEquals("built in: no file", emptyList<String>(), osCatalog.filesOf(FreeOs, OrbModel.MARK_III))

        val none = listOf(RomStatus(ownOsRev1, RomValidationState.MISSING), RomStatus(ownOsRev2, RomValidationState.MISSING))
        assertEquals(setOf<RomChoice>(FreeOs), RomCatalog.validChoices(none, OrbModel.MARK_III))
        assertEquals("with no file, AUTO is the stand-in", FreeOs, osCatalog.autoChoice(OrbModel.MARK_III, none))
        assertEquals("the ROM screen names it by its label", "FREE OS", none.first().standingIn)

        val rev2 = listOf(RomStatus(ownOsRev1, RomValidationState.MISSING), RomStatus(ownOsRev2, RomValidationState.VALID))
        assertEquals(setOf(OwnOs, FreeOs), RomCatalog.validChoices(rev2, OrbModel.MARK_III))
        assertEquals("with one revision there, AUTO is the model's own", OwnOs, osCatalog.autoChoice(OrbModel.MARK_III, rev2))
    }

    @Test
    fun aModelsOwnOsIsThereOnlyWhenOneOfItsOwnRomsIs() {
        val markTwosOs = machineRom("own-os-mark2.rom", OrbModel.MARK_II, RomNeed.Optional(FreeOs)).copy(choice = OwnOs)
        val catalog = RomCatalog(listOf(ownOsRev1, markTwosOs))
        val onlyTheMarkThrees = listOf(RomStatus(ownOsRev1, RomValidationState.VALID), RomStatus(markTwosOs, RomValidationState.MISSING))
        assertEquals(setOf(OwnOs, FreeOs), RomCatalog.validChoices(onlyTheMarkThrees, OrbModel.MARK_III))
        assertEquals("the Mark III's OS isn't the Mark II's", setOf<RomChoice>(FreeOs), RomCatalog.validChoices(onlyTheMarkThrees, OrbModel.MARK_II))
        assertEquals(FreeOs, catalog.autoChoice(OrbModel.MARK_II, onlyTheMarkThrees))
    }

    @Test
    fun aChosenOptionalRomIsNeededAndAnyOneOfItsFilesWillDo() {
        assertEquals("unasked, it's optional", emptyList<RomSpec>(), osCatalog.requiredFor(OrbModel.MARK_III, withMedia = emptySet()))
        assertEquals("the stand-in needs no file", emptyList<RomSpec>(), osCatalog.requiredFor(OrbModel.MARK_III, emptySet(), FreeOs))
        val chosen = osCatalog.requiredFor(OrbModel.MARK_III, emptySet(), OwnOs)
        assertEquals("the game asked for its own OS", listOf(ownOsRev1, ownOsRev2), chosen)
        val oneThere = chosen.map { RomStatus(it, if (it == ownOsRev2) RomValidationState.VALID else RomValidationState.MISSING) }
        assertEquals("one revision is enough", emptyList<RomStatus>(), osCatalog.missingAmong(oneThere))
        val neither = chosen.map { RomStatus(it, RomValidationState.MISSING) }
        assertEquals("with neither, both are named", chosen, osCatalog.missingAmong(neither).map { it.spec })
    }

    @Test
    fun aRomInASubfolderIsFound() {
        val basic = file("basic.bin")
        val search = catalog.findIn(listOf(folder("Machines", folder("Firmware", basic))))
        assertEquals(mapOf("basic.bin" to basic), search.found)
        assertTrue(search.complete)
    }

    @Test
    fun theCopyNearestTheTopWins() {
        val top = file("BASIC.BIN")
        assertSame(top, catalog.findIn(listOf(folder("A", file("basic.bin")), top)).found["basic.bin"])
        val shallower = file("basic.bin")
        val search = catalog.findIn(listOf(folder("A", folder("Deep", file("basic.bin"))), folder("Z", shallower)))
        assertSame(shallower, search.found["basic.bin"])
    }

    @Test
    fun aSubfolderThatCantBeReadIsSkippedAndSaidSo() {
        val kernal = file("kernal.bin")
        val search = catalog.findIn(listOf(unreadable("Locked"), kernal))
        assertEquals(mapOf("kernal.bin" to kernal), search.found)
        assertFalse(search.complete)
    }

    private class Entry(override val name: String, override val isFile: Boolean, private val inside: List<Entry>?) :
        RomFolderEntry<Entry> {
        override fun entries() = inside
    }

    private fun file(name: String) = Entry(name, isFile = true, inside = null)
    private fun folder(name: String, vararg inside: Entry) = Entry(name, isFile = false, inside = inside.toList())
    private fun unreadable(name: String) = Entry(name, isFile = false, inside = null)

    private val catalog = RomCatalog(listOf("basic.bin", "kernal.bin").map {
        RomSpec(canonicalName = it, size = 1, sha256 = "", models = setOf(OrbModel.MARK_III), usage = it, kind = RomKind.MACHINE)
    })
}
