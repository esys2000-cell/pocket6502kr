package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.ProcessLauncher
import com.rainbowdev.pocket.roms.RomNeed
import com.rainbowdev.pocket.ui.AppMachines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The family as a whole, as an app takes it. */
class AmigaFamilyTest {
    @get:Rule val folder = TemporaryFolder()

    private val family by lazy { AmigaFamily.create(folder.root, EngineProcesses(ProcessLauncher { null })) }

    @Test
    fun anAppTakesItAsItsFamily() {
        val app = AppMachines(listOf(family))
        assertEquals("the A500 first", AmigaModel.A500, app.models.default)
        assertEquals(listOf(AmigaWordLists.AMIGADOS), app.wordLists)
        assertEquals("SYS → MODEL's heading, not the C64's COMMODORE", "AMIGA", family.maker)
        assertEquals("text drawn as graphics: WORDS leaves the picture's taps to the mouse", false, AmigaModel.A500.textOnScreen)
        assertEquals("PUAE's whole frame, the border shown to start with", FrameSize(720, 574), app.startFrame)
        assertEquals("the host keeps the time, so the other machines' speeds", listOf(50, 100, 200, 300), AmigaModel.A500.speeds.presets)
    }

    @Test
    fun aGameIsTheA500sOrForWhdloadTheA1200sAndEachModelNeedsItsOwnKickstart() {
        assertEquals(AmigaModel.A500_GROUP, family.library.games.gamesGroupFor("Speedball 2.adf"))
        assertEquals("a WHDLoad game: the A1200s'", AmigaModel.A1200_GROUP, family.library.games.gamesGroupFor("Pacman.lha"))
        val roms = family.machines.roms
        assertTrue("required, no stand-in (AM-b)", roms.specs.all { it.need == RomNeed.Required })
        assertEquals(listOf(AmigaRoms.KICKSTART_13), roms.requiredFor(AmigaModel.A500, withMedia = emptySet()))
        assertEquals(listOf(AmigaRoms.KICKSTART_31_A1200), roms.requiredFor(AmigaModel.A1200, withMedia = emptySet()))
        assertEquals("an NTSC A500's is the A500's", listOf(AmigaRoms.KICKSTART_13), roms.requiredFor(AmigaModel.A500_NTSC, withMedia = emptySet()))
        assertEquals(listOf(AmigaRoms.KICKSTART_31_A1200), roms.requiredFor(AmigaModel.A1200_NTSC, withMedia = emptySet()))
    }

    @Test
    fun eachModelIsItsMachineOnItsTvNamedAsSysModelShowsIt() {
        assertEquals(
            "SYS → MODEL's names: the machine, NTSC after the American one's",
            listOf("A500", "A1200", "A500 NTSC", "A1200 NTSC"), AmigaModel.entries.map { it.label }
        )
        assertEquals("Amiga 1200 NTSC", AmigaModel.A1200_NTSC.fullName)
        assertEquals("the Kickstart on both TVs' A500s", setOf(AmigaModel.A500, AmigaModel.A500_NTSC), AmigaRoms.KICKSTART_13.models)
    }

    @Test
    fun aGameNamingItsMachineStartsItOnThePlayersTv() {
        val models = AmigaModel.CATALOG
        assertEquals(AmigaModel.A1200, models.catalogModel("A1200", AmigaModel.A500))
        assertEquals("an NTSC player's A1200 is NTSC", AmigaModel.A1200_NTSC, models.catalogModel("A1200", AmigaModel.A500_NTSC))
        assertEquals(AmigaModel.A500_NTSC, models.catalogModel("A500", AmigaModel.A1200_NTSC))
    }

    @Test
    fun aWhdloadGameStartsOnAnA1200WhateverTheAmigaLastUsedWasAndAFloppyGameOnEither() {
        val lastA500 = LastModels.of(AmigaModel.CATALOG, kept = { null }, current = AmigaModel.A500.storedId)
        val lastA1200 = lastA500.using(AmigaModel.A1200_NTSC)
        // Where AUTO may start each, as the library has it (CardMachine.autoGroupsWith): its group, then those that run it.
        val whdloadGame = listOf(AmigaModel.A1200_GROUP)
        val floppyGame = listOf(AmigaModel.A500_GROUP, AmigaModel.A1200_GROUP)
        assertTrue("the A1200s run the A500s' games", AmigaModel.A500_GROUP in AmigaModel.A1200_GROUP.runs)
        assertEquals("the A500 last used: a WHDLoad game on the first A1200", AmigaModel.A1200, lastA500.auto(whdloadGame))
        assertEquals("an A1200 last used: that one", AmigaModel.A1200_NTSC, lastA1200.auto(whdloadGame))
        assertEquals("a floppy game on the A500 last used", AmigaModel.A500, lastA500.auto(floppyGame))
        assertEquals("or on the A1200 last used", AmigaModel.A1200_NTSC, lastA1200.auto(floppyGame))
    }
}

