package com.pocket6502

import com.pocket6502.apple.core.APPLEWIN_FRAME
import com.pocket6502.apple.core.AppleModel
import com.rainbowdev.pocket.commodore.C64Model
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.ProcessLauncher
import com.rainbowdev.pocket.ui.AppMachines
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Pocket6502 takes both its families as one ([AppMachines] refuses any clash), the Apple's as the app's. */
class Pocket6502FamiliesTest {
    @get:Rule val folder = TemporaryFolder()

    private val app by lazy { AppMachines(Pocket6502Families.create(folder.root, EngineProcesses(ProcessLauncher { null }))) }

    @Test
    fun theAppTakesTheAppleThenTheCommodore() {
        assertEquals(listOf("apple", "commodore"), app.families.map { it.id })
        assertEquals("commodore", app.familyOf(C64Model.C64).id)
    }

    @Test
    fun whatWasTheAppsStaysTheApples() {
        assertEquals(AppleModel.CATALOG.default, app.models.default)
        assertEquals("mockingboard_volume_percent", app.settings.soundCardVolumeKey)
        assertEquals(APPLEWIN_FRAME, app.startFrame)
    }

    @Test
    fun aC64DiskIsTheC64s() {
        assertEquals(C64Model.GROUP, app.games.gamesGroupFor("Boulder Dash (1984)(First Star).d64"))
    }
}
