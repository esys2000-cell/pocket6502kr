package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.amiga.AmigaSlots.DF0
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.FramePacing
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** An Amiga start as Amiberry's game: the list it loads, its Kickstart, its options and ports ([AmigaMachine]). */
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
        assertEquals("A500", game.options["amiberry_model"])
        assertEquals("a PAL Amiga (AM-a)", "pal", game.options["amiberry_video_standard"])
        assertEquals("44.1 kHz, set: on the phone auto made 48 kHz's worth", "44100", game.options["amiberry_audio_rate"])
        assertEquals("the standard screen, steady: not the automatic crop, which changes size", "small", game.options["amiberry_crop_overscan"])
        assertEquals("4:3, as a TV showed it", 4f / 3f, machine.frameSize(AmigaModel.A500).width * machine.pixelAspect(AmigaModel.A500) / machine.frameSize(AmigaModel.A500).height, 1e-4f)
    }

    @Test
    fun eachModelGetsOnlyItsOwnKickstartUnderTheNameItLooksFor() {
        val a500 = File(ready(mapOf(DF0.id to DISK), AmigaModel.A500).systemFolder)
        assertEquals("1.3", File(a500, "kick13.rom").readText())
        assertTrue("a 68020 Kickstart on a 68000 stops the machine", !File(a500, "kick31.rom").exists())
        val a1200 = File(ready(mapOf(DF0.id to DISK), AmigaModel.A1200).systemFolder)
        assertEquals("3.1", File(a1200, "kick31.rom").readText())
        assertEquals("A1200", ready(emptyMap(), AmigaModel.A1200).options["amiberry_model"])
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
        assertEquals("mouse", ports.options["amiberry_port0_device"])
        assertEquals("joystick", ports.options["amiberry_port1_device"])
        assertEquals("libretro port 0 is the Amiga's port 1", "12", ports.options["amiberry_joyport_order"])
        assertEquals("the stick is pad 1", listOf(null, 1), ports.joystickPads)
        assertEquals("the Amiga mouse's two buttons", 2, ports.mouseButtons)
    }

    @Test
    fun portsSwappedAndEmptied() {
        val swapped = machine.ports(ControlPorts(AmigaPorts.PORTS, listOf(PortOccupant.Joystick(0), PortOccupant.Empty)))
        assertEquals("joystick", swapped.options["amiberry_port0_device"])
        assertEquals("none", swapped.options["amiberry_port1_device"])
        assertEquals(listOf(0, null), swapped.joystickPads)
        assertEquals("no mouse plugged in", 0, swapped.mouseButtons)
    }

    @Test
    fun amiberryKeepsTheAmigasTimeAndItsDriveLightIsALoad() {
        assertEquals(FramePacing.CORE, machine.framePacing)
        assertEquals(setOf(1), machine.loadingLights)
        assertEquals(listOf(DF0.id), machine.lights[1])
    }

    private companion object {
        const val DISK = "/disks/Speedball 2.adf"
    }
}
