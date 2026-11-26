package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.coreFolders
import com.rainbowdev.pocket.commodore.C64Slots.CARTRIDGE
import com.rainbowdev.pocket.commodore.C64Slots.DRIVE_8
import com.rainbowdev.pocket.commodore.C64Slots.PROGRAM as PROGRAM_SLOT
import com.rainbowdev.pocket.commodore.C64Slots.TAPE
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_1351
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_JOYSTICK
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_NOTHING
import com.rainbowdev.pocket.commodore.ViceOnPc.Companion.PORT_PADDLES
import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.libretro.CorePorts
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.KeyStroke
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.MediaSwap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A start as vice-libretro's game: the `.m3u` [C64Machine] writes, its ROMs and options. */
class C64MachineTest {
    @get:Rule val folders = TemporaryFolder()

    private val machine = C64Machine()
    private val roms by lazy {
        folders.newFolder("roms").also { dir ->
            C64Roms.catalog.specs.forEach { File(dir, it.canonicalName).writeText(it.usage) }
            File(dir, C64Roms.KERNAL.canonicalName).writeBytes(KERNAL)
            File(dir, C64Roms.CHARACTERS.canonicalName).writeBytes(ByteArray(4096))
        }
    }

    private fun plan(
        media: Map<SlotId, String>,
        model: MachineModel = C64Model.C64,
        romDirectory: String? = roms.path,
        familyStart: FamilyStart? = null
    ): GamePlan =
        // Each start's own empty folder, as the engine gives it.
        machine.game(engineStart(model = model, media = media, romDirectory = romDirectory, familyStart = familyStart), folders.coreFolders())

    private fun ready(media: Map<SlotId, String>, model: MachineModel = C64Model.C64, familyStart: FamilyStart? = null): LibretroGame =
        (plan(media, model, familyStart = familyStart) as GamePlan.Ready).game

    private fun m3u(media: Map<SlotId, String>, model: MachineModel = C64Model.C64, familyStart: FamilyStart? = null): String =
        File(ready(media, model, familyStart).content).readText()

    private fun refusal(media: Map<SlotId, String>, familyStart: FamilyStart? = null): String =
        ((plan(media, familyStart = familyStart) as GamePlan.CantStart).problem as StartProblem.Failed).reason

    /** The C64's ports with [first] in PORT 1 and [second] in PORT 2. */
    private fun ports(first: PortOccupant, second: PortOccupant) = ControlPorts(C64Model.PORTS, listOf(first, second))

    @Test
    fun itsModelsLoadFastByTheTapeAndDriveLights() {
        assertTrue(C64Model.entries.all { it.loadsFast })
        assertEquals(setOf(TAPE.id, DRIVE_8.id), machine.fastLoading.lights.flatMap { machine.lights.getValue(it) }.toSet())
    }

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
        assertEquals("#COMMAND:-model c64 \"$PROGRAM\"\n", m3u(mapOf(PROGRAM_SLOT.id to PROGRAM)))
        assertEquals("#COMMAND:-model c64 -1 \"$TAPE_FILE\" \"$PROGRAM\"\n", m3u(mapOf(PROGRAM_SLOT.id to PROGRAM, TAPE.id to TAPE_FILE)))
    }

    @Test
    fun aProgramStartsWithDriveEightsDiskPutInAfterTheCoreLoads() {
        val media = mapOf(PROGRAM_SLOT.id to PROGRAM, DRIVE_8.id to DISK)
        assertEquals("#COMMAND:-model c64 \"$PROGRAM\"\n", m3u(media))
        assertEquals(MediaSwap(DRIVE_8.id, C64Slots.DISKS, inAfterLoad = DISK), ready(media).swap)
    }

    @Test
    fun aProgramDoesntStartWithBothADiskAndATapeIn() {
        val plan = plan(mapOf(PROGRAM_SLOT.id to PROGRAM, DRIVE_8.id to DISK, TAPE.id to TAPE_FILE)) as GamePlan.CantStart
        assertEquals(StartProblem.Failed("A program can't start with both a disk and a tape in. Take one of them out."), plan.problem)
    }

    @Test
    fun startAProgramStartsTheDisksProgramWithAProgramIn() {
        assertEquals(
            "#COMMAND:-model c64 \"$DISK:spy vs spy\"\n$DISK:spy vs spy\n",
            m3u(mapOf(PROGRAM_SLOT.id to PROGRAM, DRIVE_8.id to DISK), familyStart = SPY)
        )
    }

    @Test
    fun aProgramDoesntStartWithACartridgeIn() {
        assertTrue(refusal(mapOf(PROGRAM_SLOT.id to PROGRAM, CARTRIDGE.id to CART)).startsWith("A program can't start while a cartridge is in"))
        assertTrue(refusal(mapOf(DRIVE_8.id to DISK, CARTRIDGE.id to CART), SPY).startsWith("A program can't start while a cartridge is in"))
    }

    @Test
    fun startAProgramStartsTheDisksFileByName() {
        // The core keeps the command line's name only when the list's disk names it too.
        assertEquals("#COMMAND:-model c64 \"$DISK:spy vs spy\"\n$DISK:spy vs spy\n", m3u(mapOf(DRIVE_8.id to DISK), familyStart = SPY))
        assertEquals(
            "#COMMAND:-model c64 -1 \"$TAPE_FILE\" \"$DISK:spy vs spy\"\n$DISK:spy vs spy\n",
            m3u(mapOf(DRIVE_8.id to DISK, TAPE.id to TAPE_FILE), familyStart = SPY)
        )
    }

    @Test
    fun startAProgramsNameIsTheCoresAsciiWithAnyCharacterForWhatCantBeTyped() {
        // Capitals unshifted; £ ↑ ← as the core's \ ^ _; what ends LOAD"…",8,1 or means something to the 1541,
        // a $ (the core reads $41 as a byte), and a byte D64Directory showed as ? go as the 1541's any character.
        val start = C64Start("A1 £↑←[]@!\",:*=\$?", "Odd")
        assertEquals("#COMMAND:-model c64 \"$DISK:a1 \\^_[]@!???????\"\n$DISK:a1 \\^_[]@!???????\n", m3u(mapOf(DRIVE_8.id to DISK), familyStart = start))
    }

    @Test
    fun startAProgramNeedsADiskInDriveEight() {
        assertEquals("Spy vs Spy is on a disk, but drive 8 is empty.", refusal(emptyMap(), SPY))
        assertEquals("Spy vs Spy is on a disk, but drive 8 is empty.", refusal(mapOf(PROGRAM_SLOT.id to PROGRAM), SPY))
    }

    @Test
    fun anotherFamilysStartIsAMistake() {
        val apples = object : FamilyStart { override val title = "an Apple start" }
        assertThrows(IllegalArgumentException::class.java) { plan(mapOf(DRIVE_8.id to DISK), familyStart = apples) }
    }

    @Test
    fun aFileNameWithAQuoteIsRefused() {
        val plan = plan(mapOf(DRIVE_8.id to "/disks/say \"hi\".d64")) as GamePlan.CantStart
        assertEquals(
            StartProblem.Failed("The C64 can't open say \"hi\".d64 because its file name contains \"."),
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
    fun theDrivesRomGoesInWhenDriveEightCanTakeADiskDuringPlay() {
        fun drives(media: Map<SlotId, String>) = File(ready(media).systemFolder).resolve("vice/DRIVES/dos1541ii-251968-03.bin").isFile
        assertTrue(drives(mapOf(PROGRAM_SLOT.id to PROGRAM)))
        assertTrue(drives(emptyMap()))
        assertFalse("drive 8 can't take a disk during play", drives(mapOf(TAPE.id to TAPE_FILE)))
        File(roms, C64Roms.DRIVE.canonicalName).delete()
        assertFalse("not needed to start", drives(mapOf(PROGRAM_SLOT.id to PROGRAM)))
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
    fun aKernalWithoutItsKeyboardTablesStopsTheStart() {
        File(roms, C64Roms.KERNAL.canonicalName).writeBytes(ByteArray(8192) { 0xFF.toByte() })
        assertTrue(plan(emptyMap()) is GamePlan.CantStart)
    }

    @Test
    fun theStartsKeyboardIsMadeFromItsKernal() {
        val keyboard = (plan(emptyMap()) as GamePlan.Ready).keyboard
        assertEquals("the test KERNAL's A key types A", KeyStroke(checkNotNull(C64Keyboard.strokeFor("A")).key, 0), keyboard.typing.strokes['A'.code])
        assertEquals("and nothing else", KeyStroke.NONE, keyboard.typing.strokes['B'.code])
    }

    @Test
    fun driveEightSwapsDisksAndTheOptionsAreTheMachines() {
        val ready = ready(mapOf(DRIVE_8.id to DISK))
        assertEquals(MediaSwap(DRIVE_8.id, setOf("d64", "g64", "nib")), ready.swap)
        assertEquals(
            mapOf("vice_read_vicerc" to "disabled", "vice_crop" to "disabled", "vice_drive_sound_emulation" to "disabled"),
            ready.options
        )
        assertFalse(machine.resetStartsMedia)
    }

    @Test
    fun driveEightSwapsOnlyWhenTheCoresListIsItsDisks() {
        val swaps = listOf(
            emptyMap(), mapOf(DRIVE_8.id to DISK), mapOf(PROGRAM_SLOT.id to PROGRAM), mapOf(PROGRAM_SLOT.id to PROGRAM, DRIVE_8.id to DISK),
            mapOf(DRIVE_8.id to DISK, TAPE.id to TAPE_FILE), mapOf(DRIVE_8.id to DISK, CARTRIDGE.id to CART)
        )
        for (media in swaps) assertEquals(media.toString(), DRIVE_8.id, ready(media).swap?.slot)
        // The core would list the cartridge or the tape, and a disk swapped in would take it out.
        val waits = listOf(mapOf(TAPE.id to TAPE_FILE), mapOf(CARTRIDGE.id to CART), mapOf(PROGRAM_SLOT.id to PROGRAM, TAPE.id to TAPE_FILE))
        for (media in waits) assertEquals(media.toString(), null, ready(media).swap)
    }

    @Test
    fun theFrameIsThePalOrNtscScreenWithItsBorderAndHidingItLeavesTheScreen() {
        assertEquals(FrameSize(384, 272), machine.frameSize(C64Model.C64))
        assertEquals(FrameSize(384, 247), machine.frameSize(C64Model.C64_NTSC))
        assertEquals(FrameSize(384, 272), machine.frameSize(C64Model.C64C))
        for (model in C64Model.entries) {
            assertEquals(model.label, FrameSize(320, 200), machine.border.crop(model).of(machine.frameSize(model)))
        }
    }

    @Test
    fun asItStartsTheStickIsInPort2AsRetroPad0() {
        val sticks = wiring(corePort = 2, PORT_NOTHING, PORT_JOYSTICK, pads = listOf(null, 0))
        assertEquals(sticks, machine.ports(C64Model.PORTS.default))
        assertEquals("a start without ports is the same", sticks, machine.ports(null))
    }

    @Test
    fun theStickInPort1IsRetroPad1TheOneTheCoreGivesTheOtherPort() {
        assertEquals(wiring(corePort = 2, PORT_JOYSTICK, PORT_NOTHING, pads = listOf(1, null)), machine.ports(ports(STICK, EMPTY)))
    }

    @Test
    fun withTheStickOutNoPortHasARetroPad() {
        assertEquals(wiring(corePort = 2, PORT_NOTHING, PORT_NOTHING, pads = listOf(null, null)), machine.ports(ports(EMPTY, EMPTY)))
        assertEquals(
            wiring(corePort = 1, PORT_1351, PORT_NOTHING, pads = listOf(null, null), mouseButtons = 2),
            machine.ports(ports(MOUSE_1351, EMPTY))
        )
    }

    @Test
    fun the1351GoesInItsPortAndTheStickInTheOtherIsRetroPad1() {
        assertEquals(
            wiring(corePort = 1, PORT_1351, PORT_JOYSTICK, pads = listOf(null, 1), mouseButtons = 2),
            machine.ports(ports(MOUSE_1351, STICK))
        )
        assertEquals(
            wiring(corePort = 2, PORT_JOYSTICK, PORT_1351, pads = listOf(1, null), mouseButtons = 2),
            machine.ports(ports(STICK, MOUSE_1351))
        )
    }

    @Test
    fun paddlesAreTheRetroPadOfTheirPortBesideTheStick() {
        assertEquals(
            wiring(corePort = 2, PORT_PADDLES, PORT_JOYSTICK, pads = listOf(null, 0), dialPad = 1),
            machine.ports(ports(PADDLES, STICK))
        )
    }

    @Test
    fun the1351AndPaddlesGoInTogetherThe1351OnRetroPad0() {
        assertEquals(
            wiring(corePort = 1, PORT_1351, PORT_PADDLES, pads = listOf(null, null), mouseButtons = 2, dialPad = 1),
            machine.ports(ports(MOUSE_1351, PADDLES))
        )
        assertEquals(
            wiring(corePort = 2, PORT_PADDLES, PORT_1351, pads = listOf(null, null), mouseButtons = 2, dialPad = 1),
            machine.ports(ports(PADDLES, MOUSE_1351))
        )
    }

    @Test
    fun everyWiringSetsTheSameOptionsForTheSamePorts() {
        val hardware = C64Model.PORTS
        val wirings = listOf(machine.ports(null)) + hardware.offers(0).flatMap { first ->
            hardware.offers(1).map { second -> machine.ports(hardware.default.with(0, first).with(1, second)) }
        }
        assertEquals(1, wirings.map { it.options.keys to it.joystickPads.size }.distinct().size)
        assertTrue(machine.wiresControlPorts)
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
        val SPY = C64Start("SPY VS SPY", "Spy vs Spy")
        val STICK = PortOccupant.Joystick(0)
        val EMPTY = PortOccupant.Empty
        val MOUSE_1351 = PortOccupant.Device(C64PortDevice.MOUSE_1351)
        val PADDLES = PortOccupant.Device(C64PortDevice.PADDLES)

        /** The core options that put [port1] and [port2] in, RetroPad 0 driving [corePort] (from 1), paddles on a stick. */
        fun wiring(corePort: Int, port1: String, port2: String, pads: List<Int?>, mouseButtons: Int = 0, dialPad: Int? = null) =
            CorePorts(
                mapOf(
                    "vice_joyport" to "$corePort", "vice_paddles_input" to "analog",
                    "vice_joyport1_device" to port1, "vice_joyport2_device" to port2
                ),
                pads, mouseButtons, dialPad
            )

        /**
         * A KERNAL of 8 KB whose screen editor's four table pointers ($EB79)
         * lead inside it: its A key types A, and nothing else types anything.
         */
        val KERNAL = ByteArray(0x2000) { 0xFF.toByte() }.also { kernal ->
            val tables = 0xEB81
            for (level in 0 until 4) {
                val table = tables + level * C64KeyMatrix.SIZE
                kernal[0xEB79 - 0xE000 + 2 * level] = (table and 0xFF).toByte()
                kernal[0xEB79 - 0xE000 + 2 * level + 1] = (table shr 8).toByte()
            }
            kernal[tables - 0xE000 + C64KeyMatrix.KEYS.indexOf("A")] = 'A'.code.toByte()
        }
    }
}
