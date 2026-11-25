package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.roms.RomNeed
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.ProcessLauncher
import com.rainbowdev.pocket.ui.AppMachines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The family as a whole, as an app takes it. */
class AtariFamilyTest {
    @get:Rule val folder = TemporaryFolder()

    private val family by lazy { AtariFamily.create(folder.root, EngineProcesses(ProcessLauncher { null })) }

    @Test
    fun anAppTakesItAsItsFamily() {
        val app = AppMachines(listOf(family))
        assertEquals("the 130XE first (A-b)", AtariModel.XE_130, app.models.default)
        assertEquals(listOf(AtariWordLists.BASIC), app.wordLists)
        assertNull(app.settings.soundCardVolumeKey)
        assertEquals(FrameSize(336, 240), app.startFrame)
    }

    @Test
    fun eachModelIsItsMachineOnItsTvNamedAsSysModelShowsIt() {
        assertEquals(
            "SYS → MODEL's names: the machine, NTSC after the American one's",
            listOf("800XL", "130XE", "400/800", "800XL NTSC", "130XE NTSC", "400/800 NTSC"),
            AtariModel.entries.map { it.label }
        )
        assertEquals("Atari 400/800 NTSC", AtariModel.ORIGINAL_800_NTSC.fullName)
        assertEquals("a catalog names the machine, not its TV", "130XE", AtariModel.XE_130_NTSC.catalogName)
        assertEquals("four ports on the 400/800 on either TV", AtariPorts.ORIGINAL, AtariModel.ORIGINAL_800_NTSC.controlPorts)
        assertEquals(setOf(AtariModel.ORIGINAL_800, AtariModel.ORIGINAL_800_NTSC), AtariRoms.OS_B.models)
        assertEquals(
            "the XL OS on both TVs' 800XLs and 130XEs",
            setOf(AtariModel.XL_800, AtariModel.XL_800_NTSC, AtariModel.XE_130, AtariModel.XE_130_NTSC), AtariRoms.XL_OS.models
        )
    }

    @Test
    fun everyGameStartsInTheOneGroupAndNeedsNoRom() {
        val rules = family.library.games
        assertEquals(AtariModel.GROUP, rules.gamesGroupFor("Winter Games.atr"))
        assertEquals(AtariModel.GROUP, rules.group(AtariModel.GROUP.id))
        val roms = family.machines.roms
        assertTrue("Atari's own ROMs are optional", roms.specs.all { it.need is RomNeed.Optional })
        AtariModel.entries.forEach { model ->
            assertEquals("${model.label} needs none: AltirraOS is built in", emptyList<Any>(), roms.requiredFor(model, withMedia = emptySet()))
        }
    }

    @Test
    fun aGameStartsOnAtarisOwnOsWhenItsThereElseTheAltirraOsAndCanChoose() {
        val roms = family.machines.roms
        assertEquals("AUTO's order", listOf(AtariOs.ATARI, AtariOs.ALTIRRA), roms.choicesFor(AtariModel.GROUP))
        assertEquals("either XL revision", listOf("ATARIXL.ROM", "ATARIXE.ROM"), roms.filesOf(AtariOs.ATARI, AtariModel.XL_800))
        assertEquals("OS B or OS A", listOf("ATARIOSB.ROM", "ATARIOSA.ROM"), roms.filesOf(AtariOs.ATARI, AtariModel.ORIGINAL_800_NTSC))
        assertEquals(emptyList<String>(), roms.filesOf(AtariOs.ALTIRRA, AtariModel.XE_130))
        assertEquals("a game that chose Atari's OS needs one", listOf(AtariRoms.XL_OS, AtariRoms.XE_OS),
            roms.requiredFor(AtariModel.XE_130, withMedia = emptySet(), choice = AtariOs.ATARI))
    }

    @Test
    fun aDiskSetIsOneGame() {
        val disks = listOf("Tass Times in Tonetown _ side A.atr", "Tass Times in Tonetown _ side B.atr", "Dimo's Castle.atr")
        assertEquals(2, family.library.games.naming.groups(disks).size)
    }

    @Test
    fun itReadsDos2DisksProgramsAndEveryModelStartsThem() {
        assertEquals(listOf(AtariDosPrograms), family.library.programs)
        assertTrue(AtariModel.entries.all { it.startsPrograms })
    }
}
