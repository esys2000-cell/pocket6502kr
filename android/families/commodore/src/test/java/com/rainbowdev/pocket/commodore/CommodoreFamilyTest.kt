package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrameSize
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
class CommodoreFamilyTest {
    @get:Rule val folder = TemporaryFolder()

    private val family by lazy {
        CommodoreFamily.create(folder.root, EngineProcesses(ProcessLauncher { null }))
    }

    @Test
    fun anAppTakesItAsItsFamily() {
        val app = AppMachines(listOf(family))
        assertEquals(C64Model.C64, app.models.default)
        assertEquals(listOf(C64WordLists.BASIC), app.wordLists)
        assertNull(app.settings.soundCardVolumeKey)
        assertEquals(FrameSize(384, 272), app.startFrame)
    }

    @Test
    fun everyGameStartsInTheOneGroupWithNoRomToChoose() {
        val rules = family.library.games
        assertEquals(C64Model.GROUP, rules.gamesGroupFor("Boulder Dash (1984)(First Star).d64"))
        assertEquals(C64Model.GROUP, rules.group(C64Model.GROUP.id))
        assertEquals(emptyList<Any>(), family.machines.roms.choicesFor(C64Model.GROUP))
        assertEquals(emptyList<String>(), rules.catalogAssets)
    }

    @Test
    fun aTosecDiskSetIsOneGame() {
        val disks = listOf(
            "Ultima V - Warriors of Destiny (1988)(Origin)(Disk 1 of 3 Side A)[!].d64",
            "Ultima V - Warriors of Destiny (1988)(Origin)(Disk 2 of 3 Side A)[!].d64",
            "Boulder Dash (1984)(First Star).d64"
        )
        assertEquals(listOf(listOf(0, 1), listOf(2)), family.library.games.naming.groups(disks))
    }

    @Test
    fun drive8sProgramsAreRead() {
        assertTrue(family.library.programs.any { "d64" in it.extensions })
    }
}
