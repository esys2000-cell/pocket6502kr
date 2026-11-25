package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.amiga.AmigaSlots.DF0
import com.rainbowdev.pocket.amiga.AmigaSlots.DF1
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** An Amiga start as PUAE's game: the list it loads, its Kickstart, its options and ports ([AmigaMachine]). */
class AmigaMachineTest {
    @get:Rule val folders = TemporaryFolder()

    private val machine = AmigaMachine()

    /** A ROM folder holding the A500's and the A1200's Kickstarts, as ROM SETUP keeps them (by name, checked on import). */
    private val roms: File by lazy {
        folders.newFolder("roms").apply {
            File(this, AmigaRoms.KICKSTART_13.canonicalName).writeText("1.3")
            File(this, AmigaRoms.KICKSTART_31_A1200.canonicalName).writeText("3.1")
        }
    }

    private fun plan(media: Map<SlotId, String>, model: MachineModel = AmigaModel.A500, romDirectory: String? = roms.path): GamePlan =
        machine.game(engineStart(model = model, media = media, romDirectory = romDirectory), folders.newFolder())

    private fun ready(media: Map<SlotId, String>, model: MachineModel = AmigaModel.A500): LibretroGame =
        (plan(media, model) as GamePlan.Ready).game

    @Test
    fun df0sDiskIsTheCoresListAndSwapsDuringPlay() {
        val game = ready(mapOf(DF0.id to DISK))
        assertEquals("$DISK\n", File(game.content).readText())
        assertEquals(DF0.id, game.swap?.slot)
        assertEquals("A500", game.options["puae_model"])
        assertEquals("a PAL Amiga (AM-a)", "PAL", game.options["puae_video_standard"])
        assertEquals("unset, PUAE looks for no Kickstart and starts AROS", "auto", game.options["puae_kickstart"])
        assertEquals("the crop is VIEW → BORDER's, set by the engine at the start", null, game.options["puae_crop"])
        assertEquals("no drive clicks: 100 is PUAE's silent", "100", game.options["puae_floppy_sound"])
        assertEquals("one picture size whatever a screen asks", "hires" to "double", game.options["puae_video_resolution"] to game.options["puae_video_vresolution"])
    }

    @Test
    fun eachTvsAmigaHasItsOwnStandardFrameAndScreen() {
        for ((model, lines) in listOf(AmigaModel.A500 to 256, AmigaModel.A500_NTSC to 200)) {
            val tv = model.tv.coreValue
            assertEquals("the $tv Amiga", tv, ready(mapOf(DF0.id to DISK), model).options["puae_video_standard"])
            val screen = machine.border.hiddenScreen(model)
            assertEquals("BORDER off's picture area: the $tv standard screen, 320 × $lines in hires lines doubled", FrameSize(640, lines * 2), screen)
            assertEquals("the $tv standard screen at 4:3, as its TV showed it", 4f / 3f, screen.width * machine.pixelAspect(model) / screen.height, 1e-4f)
        }
        assertEquals("PUAE's whole PAL frame", FrameSize(720, 574), machine.frameSize(AmigaModel.A1200))
        assertEquals("PUAE's whole NTSC frame", FrameSize(720, 484), machine.frameSize(AmigaModel.A1200_NTSC))
    }

    @Test
    fun theBorderShownIsTheWholeFrameWhereATvShowedItHiddenPuaesCrop() {
        val border = machine.border
        assertEquals("on: nothing cropped, the screen not moved to centre each game",
            mapOf("puae_crop" to "disabled", "puae_vertical_pos" to "0", "puae_horizontal_pos" to "0"), border.options(true))
        assertEquals("off: each screen cropped to the game's window, centred",
            mapOf("puae_crop" to "auto", "puae_vertical_pos" to "auto", "puae_horizontal_pos" to "auto"), border.options(false))
    }

    @Test
    fun eachModelGetsOnlyItsOwnKickstartUnderTheNamePuaeLooksFor() {
        val a500 = File(ready(mapOf(DF0.id to DISK), AmigaModel.A500).systemFolder)
        assertEquals("1.3", File(a500, "kick34005.A500").readText())
        assertTrue("a 68020 Kickstart on a 68000 stops the machine", !File(a500, "kick40068.A1200").exists())
        val a1200 = File(ready(mapOf(DF0.id to DISK), AmigaModel.A1200).systemFolder)
        assertEquals("3.1", File(a1200, "kick40068.A1200").readText())
        assertEquals("A1200", ready(emptyMap(), AmigaModel.A1200).options["puae_model"])
    }

    @Test
    fun anNtscAmigaIsItsMachineAndTakesTheSameKickstart() {
        for ((ntsc, pal) in listOf(AmigaModel.A500_NTSC to AmigaModel.A500, AmigaModel.A1200_NTSC to AmigaModel.A1200)) {
            val game = ready(mapOf(DF0.id to DISK), ntsc)
            assertEquals("PUAE builds the same machine", pal.core.value, game.options["puae_model"])
            val kickstart = File(game.systemFolder, pal.core.kickstart)
            assertTrue("the video chip set the TV, not the ROM: ${ntsc.label} takes ${pal.label}'s Kickstart", kickstart.isFile)
        }
    }

    @Test
    fun df1sDiskFollowsDf0sInTheListPuaeFillsTheDrivesFrom() {
        val game = ready(mapOf(DF0.id to DISK, DF1.id to SECOND))
        assertEquals("DF0's, then DF1's", "$DISK\n$SECOND\n", File(game.content).readText())
        assertEquals("each in its own drive", "enabled", game.options["puae_floppy_multidrive"])
        assertEquals("only DF0's disks swap during play", DF0.id, game.swap?.slot)
    }

    @Test
    fun df1sDiskAloneDoesntStartTheAmigaSayingWhy() {
        val plan = plan(mapOf(DF1.id to SECOND))
        assertEquals(AmigaMachine.DF1_NEEDS_DF0, ((plan as GamePlan.CantStart).problem as StartProblem.Failed).reason)
    }

    @Test
    fun eachDriveHasItsLightAndWriteProtect() {
        assertEquals(mapOf(3 to listOf(DF0.id), 4 to listOf(DF1.id)), machine.lights)
        assertEquals(setOf(DF0.id, DF1.id), machine.writeProtectable)
        assertEquals("the core's drives 1 and 2 report their heads", mapOf(1 to DF0.id, 2 to DF1.id), machine.heads)
    }

    @Test
    fun withoutItsKickstartAModelDoesntStart() {
        val noRoms = plan(mapOf(DF0.id to DISK), romDirectory = folders.newFolder("empty").path)
        val reason = ((noRoms as GamePlan.CantStart).problem as StartProblem.Failed).reason
        assertTrue("says which ROM and where to add it: $reason", "Kickstart" in reason && "SYS → ROMS" in reason)
        assertTrue("no ROM folder at all", plan(emptyMap(), romDirectory = null) is GamePlan.CantStart)
    }

    @Test
    fun theMouseStartsInPort1AndTheJoystickInPort2() {
        val ports = machine.ports(null)
        assertEquals("libretro's mouse is port 1's", "enabled", ports.options["puae_physicalmouse"])
        assertEquals("port 2's stick is PUAE's pad 0", listOf(null, 0), ports.joystickPads)
        assertEquals("the Amiga mouse's two buttons", 2, ports.mouseButtons)
    }

    @Test
    fun aStickInPort1IsPad1AndNoMouseIsRead() {
        val swapped = machine.ports(ControlPorts(AmigaPorts.PORTS, listOf(PortOccupant.Joystick(0), PortOccupant.Empty)))
        assertEquals("port 1's stick is PUAE's pad 1", listOf(1, null), swapped.joystickPads)
        assertEquals("no mouse plugged in", "disabled", swapped.options["puae_physicalmouse"])
        assertEquals(0, swapped.mouseButtons)
    }

    @Test
    fun theMouseGoesInPort1Only() {
        assertEquals("PUAE reads libretro's mouse in port 1 alone", listOf(true, false), (0..1).map(AmigaPortDevice.MOUSE::fits))
    }

    @Test
    fun fastLoadingIsPuaesTurboFloppyNotTheDriveLight() {
        val fast = machine.fastLoading
        assertEquals("on: no rotation", mapOf("puae_floppy_speed" to "0"), fast.options(true))
        assertEquals("off: 300 RPM", mapOf("puae_floppy_speed" to "100"), fast.options(false))
    }

    private companion object {
        const val DISK = "/disks/Speedball 2.adf"
        const val SECOND = "/disks/Speedball 2 (disk 2).adf"
    }
}
