package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.C64Slots.CARTRIDGE
import com.rainbowdev.pocket.commodore.C64Slots.DRIVE_8
import com.rainbowdev.pocket.commodore.C64Slots.TAPE
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.MediaSwap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A start as vice-libretro's game: the `.m3u` [C64Machine] writes, its ROMs and options. */
class C64MachineTest {
    @get:Rule val folders = TemporaryFolder()

    private val machine = C64Machine()
    private val roms by lazy { folders.newFolder("roms").also { dir -> C64Roms.catalog.specs.forEach { File(dir, it.canonicalName).writeText(it.usage) } } }

    private fun plan(media: Map<SlotId, String>, model: MachineModel = C64Model.C64, romDirectory: String? = roms.path): GamePlan =
        // Each start's own empty folder, as the engine gives it.
        machine.game(engineStart(model = model, media = media, romDirectory = romDirectory), folders.newFolder())

    private fun ready(media: Map<SlotId, String>, model: MachineModel = C64Model.C64): LibretroGame =
        (plan(media, model) as GamePlan.Ready).game

    private fun m3u(media: Map<SlotId, String>, model: MachineModel = C64Model.C64): String =
        File(ready(media, model).content).readText()

    @Test
    fun withNothingInTheC64WaitsAtBasic() {
        assertEquals("#COMMAND:-model c64\n", m3u(emptyMap()))
    }

    @Test
    fun aDiskStartsItsFirstProgramAndIsTheListsOneDisk() {
        assertEquals("#COMMAND:-model c64 \"$DISK\"\n$DISK\n", m3u(mapOf(DRIVE_8.id to DISK)))
    }

    @Test
    fun aTapeStartsItsProgram() {
        assertEquals("#COMMAND:-model c64 \"$TAPE_FILE\"\n", m3u(mapOf(TAPE.id to TAPE_FILE)))
    }

    @Test
    fun aDiskStartsBeforeATape() {
        assertEquals(
            "#COMMAND:-model c64 -1 \"$TAPE_FILE\" \"$DISK\"\n$DISK\n",
            m3u(mapOf(DRIVE_8.id to DISK, TAPE.id to TAPE_FILE))
        )
    }

    @Test
    fun aCartridgeStartsItselfWithTheOthersOnlyPutIn() {
        assertEquals("#COMMAND:-model c64 -cartcrt \"$CART\"\n", m3u(mapOf(CARTRIDGE.id to CART)))
        assertEquals(
            "#COMMAND:-model c64 -cartcrt \"$CART\" -1 \"$TAPE_FILE\" -8 \"$DISK\"\n$DISK\n",
            m3u(mapOf(DRIVE_8.id to DISK, TAPE.id to TAPE_FILE, CARTRIDGE.id to CART))
        )
    }

    @Test
    fun aProgramStartsButIsNeverOnTheList() {
        // The core's list puts a program in its cartridge port: swapping it out would reset the C64.
        assertEquals("#COMMAND:-model c64 \"$PROGRAM\"\n", m3u(mapOf(DRIVE_8.id to PROGRAM)))
        assertEquals("#COMMAND:-model c64 -1 \"$TAPE_FILE\" \"$PROGRAM\"\n", m3u(mapOf(DRIVE_8.id to PROGRAM, TAPE.id to TAPE_FILE)))
    }

    @Test
    fun aProgramDoesntStartWithACartridgeIn() {
        val plan = plan(mapOf(DRIVE_8.id to PROGRAM, CARTRIDGE.id to CART)) as GamePlan.CantStart
        assertTrue((plan.problem as StartProblem.Failed).reason.startsWith("A program in drive 8"))
    }

    @Test
    fun aFileNameWithAQuoteIsRefused() {
        val plan = plan(mapOf(DRIVE_8.id to "/disks/say \"hi\".d64")) as GamePlan.CantStart
        assertEquals(
            StartProblem.Failed("The C64 can't open say \"hi\".d64: a file name with \" in it doesn't fit its command line."),
            plan.problem
        )
    }

    @Test
    fun eachModelIsVicesModel() {
        assertEquals("#COMMAND:-model ntsc\n", m3u(emptyMap(), C64Model.C64_NTSC))
        assertEquals("#COMMAND:-model c64c\n", m3u(emptyMap(), C64Model.C64C))
    }

    @Test
    fun theRomsAreCopiedWhereTheCoreReadsThem() {
        val system = File(ready(mapOf(DRIVE_8.id to DISK)).systemFolder)
        assertEquals(
            setOf("vice/C64/basic-901226-01.bin", "vice/C64/kernal-901227-03.bin", "vice/C64/chargen-901225-01.bin", "vice/DRIVES/dos1541ii-251968-03.bin"),
            system.walkTopDown().filter { it.isFile }.map { it.relativeTo(system).path }.toSet()
        )
        assertEquals(C64Roms.DRIVE.usage, system.resolve("vice/DRIVES/dos1541ii-251968-03.bin").readText())
    }

    @Test
    fun theDrivesRomIsNeededOnlyWithMediaInDriveEight() {
        File(roms, C64Roms.DRIVE.canonicalName).delete()
        val system = File(ready(mapOf(TAPE.id to TAPE_FILE)).systemFolder)
        assertFalse(system.resolve("vice/DRIVES").exists())
        assertEquals(
            GamePlan.CantStart(StartProblem.MissingRom(listOf("dos1541ii-251968-03.bin"))),
            plan(mapOf(DRIVE_8.id to DISK))
        )
    }

    @Test
    fun aMissingRomStopsTheStart() {
        File(roms, C64Roms.KERNAL.canonicalName).delete()
        assertEquals(GamePlan.CantStart(StartProblem.MissingRom(listOf("kernal-901227-03.bin"))), plan(emptyMap()))
        assertEquals(
            GamePlan.CantStart(StartProblem.MissingRom(listOf("basic-901226-01.bin"))),
            plan(emptyMap(), romDirectory = null)
        )
    }

    @Test
    fun driveEightSwapsDisksAndTheOptionsAreTheMachines() {
        val ready = ready(mapOf(DRIVE_8.id to DISK))
        assertEquals(MediaSwap(DRIVE_8.id, setOf("d64", "g64")), ready.swap)
        assertEquals(mapOf("vice_read_vicerc" to "disabled", "vice_joyport" to "2"), ready.options)
        assertFalse(machine.resetStartsMedia)
    }

    @Test
    fun driveEightSwapsOnlyWhenTheCoresListIsItsDisks() {
        val swaps = listOf(
            emptyMap(), mapOf(DRIVE_8.id to DISK), mapOf(DRIVE_8.id to PROGRAM),
            mapOf(DRIVE_8.id to DISK, TAPE.id to TAPE_FILE), mapOf(DRIVE_8.id to DISK, CARTRIDGE.id to CART)
        )
        for (media in swaps) assertEquals(media.toString(), DRIVE_8.id, ready(media).swap?.slot)
        // The core would list the cartridge or the tape, and a disk swapped in would take it out.
        val waits = listOf(mapOf(TAPE.id to TAPE_FILE), mapOf(CARTRIDGE.id to CART), mapOf(DRIVE_8.id to PROGRAM, TAPE.id to TAPE_FILE))
        for (media in waits) assertEquals(media.toString(), null, ready(media).swap)
    }

    @Test
    fun theFrameIsThePalOrNtscScreenWithItsBorderOrWithout() {
        assertEquals(FrameSize(384, 272), machine.frameSize(C64Model.C64, showBorder = true))
        assertEquals(FrameSize(384, 247), machine.frameSize(C64Model.C64_NTSC, showBorder = true))
        assertEquals(FrameSize(384, 272), machine.frameSize(C64Model.C64C, showBorder = true))
        assertEquals(FrameSize(320, 200), machine.frameSize(C64Model.C64_NTSC, showBorder = false))
    }

    @Test
    fun everyJoystickPortHasARetroPad() {
        for (model in C64Model.entries) assertEquals(model.joystickPorts.count, machine.joystickPads.size)
        assertEquals(listOf(0, 1), machine.joystickPads.sorted())
        assertEquals(0, machine.joystickPads[C64Model.PORTS.default])
    }

    @Test
    fun theSpeedsAreTheModelsPresets() {
        assertEquals(50..300, machine.speedLimits(C64Model.C64))
        assertEquals(listOf("0.5X", "1X", "2X", "3X"), C64Model.SPEEDS.presets.map(C64Model.SPEEDS::label))
    }

    private companion object {
        const val DISK = "/media/_8_cache.d64"
        const val PROGRAM = "/media/_8_cache.prg"
        const val TAPE_FILE = "/media/my tape.t64"
        const val CART = "/media/_cart_cache.crt"
    }
}
