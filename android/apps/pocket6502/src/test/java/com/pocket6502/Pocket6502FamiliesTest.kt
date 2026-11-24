package com.pocket6502

import com.pocket6502.apple.core.APPLEWIN_FRAME
import com.pocket6502.apple.core.AppleModel
import com.rainbowdev.pocket.amiga.AmigaFamily
import com.rainbowdev.pocket.amiga.AmigaModel
import com.rainbowdev.pocket.atari.AtariModel
import com.rainbowdev.pocket.commodore.C64Model
import com.rainbowdev.pocket.libretro.EngineProcesses
import com.rainbowdev.pocket.libretro.ProcessLauncher
import com.rainbowdev.pocket.ui.AppMachines
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Pocket6502 takes its families as one ([AppMachines] refuses any clash), the Apple's as the app's. */
class Pocket6502FamiliesTest {
    @get:Rule val folder = TemporaryFolder()

    private fun families(android: Int) = Pocket6502Families.create(folder.root, EngineProcesses(ProcessLauncher { null }), android)

    private val app by lazy { AppMachines(families(AmigaFamily.MINIMUM_ANDROID)) }

    @Test
    fun theAppTakesTheAppleThenTheCommodoreThenTheAtariThenTheAmiga() {
        assertEquals(listOf("apple", "commodore", "atari", "amiga"), app.families.map { it.id })
        assertEquals("commodore", app.familyOf(C64Model.C64).id)
        assertEquals("atari", app.familyOf(AtariModel.XE_130).id)
        assertEquals("amiga", app.familyOf(AmigaModel.A500).id)
    }

    @Test
    fun beforeAndroid9TheAmigaIsntOffered() {
        val android8 = AppMachines(families(AmigaFamily.MINIMUM_ANDROID - 1))
        assertEquals("its core needs Android 9 (AM-d)", listOf("apple", "commodore", "atari"), android8.families.map { it.id })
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

    @Test
    fun anAtariDiskIsTheAtaris() {
        assertEquals(AtariModel.GROUP, app.games.gamesGroupFor("Winter Games.atr"))
    }
}
