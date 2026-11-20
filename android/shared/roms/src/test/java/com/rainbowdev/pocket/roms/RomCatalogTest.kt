package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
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
        assertEquals("grand-b.rom", catalog.fileOf(OrbRom.ROM_B))
        assertEquals(OrbRom.ROM_B, catalog.choice(OrbModel.GRAND_GROUP, OrbRom.ROM_B.label))
        assertNull("a Mark game has no ROM choice", catalog.choice(OrbModel.MARK_GROUP, OrbRom.ROM_B.label))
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
