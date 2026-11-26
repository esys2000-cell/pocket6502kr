package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.libretro.CoreFastLoading
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.libretro.CoreFolders
import com.rainbowdev.pocket.libretro.CorePorts
import com.rainbowdev.pocket.libretro.CoreTapeDeck
import com.rainbowdev.pocket.libretro.CoreTextScreen
import com.rainbowdev.pocket.libretro.CoreVideoModes
import com.rainbowdev.pocket.libretro.FrameCrop
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LibretroMachine
import com.rainbowdev.pocket.libretro.MediaSwap
import com.rainbowdev.pocket.libretro.ScreenBorder
import com.rainbowdev.pocket.libretro.PackedDisks
import com.rainbowdev.pocket.roms.RomSpec
import java.io.File

/**
 * vice-libretro's C64 (x64sc) for the libretro engine (SHARED_MODULES_DESIGN.md 9.11).
 *
 * A start is one `.m3u`: a `#COMMAND:` line with the model and the file in
 * each slot, then drive 8's disk as the list's one line, so drive 8 is what
 * swaps during play. On the command line a bare file name is what starts
 * the machine: a cartridge starts itself; without one, the program, else
 * drive 8's first program, else the tape's; with nothing in, the C64 waits
 * at BASIC. With the program, drive 8's disk goes in once the core has
 * loaded ([MediaSwap.inAfterLoad]), as the core would start it instead.
 * START A PROGRAM ([C64Start]) names drive 8's program to start, as VICE's
 * `disk.d64:NAME`, on both lines: the core starts the command line's, and
 * keeps it only when the list's disk names it too.
 */
class C64Machine(
    /** The core: the library packed in the app, or the PC tests' build of it. */
    override val coreLibrary: String = CORE_LIBRARY
) : LibretroMachine {
    override val wiresControlPorts: Boolean get() = true

    /**
     * CONTROL PORT 1 and 2, the model's own before a start. Each port's
     * `vice_joyportN_device` is what's in it, NOTHING an empty port
     * (patch 0004). RetroPad 0 drives the port `vice_joyport` names (the
     * 1351's, else PORT 2), where the host's mouse is read; RetroPad 1 the
     * other. The stick and the paddles are their port's RetroPad: the
     * paddles read its left stick (`vice_paddles_input`, patch 0005), paddle
     * 1 across and paddle 2 down, and fire as a stick's.
     */
    override fun ports(ports: ControlPorts?): CorePorts {
        val wired = ports ?: C64Model.PORTS.default
        val mouse = wired.takenBy(PortInput.Mouse) as? PortOccupant.Device
        val corePort = wired.portOf(PortInput.Mouse) ?: DEFAULT_CORE_PORT
        fun pad(port: Int) = if (port == corePort) 0 else 1
        val occupants = wired.occupants
        val pads = occupants.mapIndexed { port, it -> if (it is PortOccupant.Joystick) pad(port) else null }
        val options = mapOf(JOYPORT to "${corePort + 1}", PADDLES_INPUT to PADDLES_ON_STICK) +
            occupants.mapIndexed { port, it -> "vice_joyport${port + 1}_device" to viceDevice(it) }
        return CorePorts(
            options, pads,
            mouseButtons = mouse?.let { C64PortDevice.of(it.choice.index).buttons } ?: 0,
            dialPad = wired.portOf(PortInput.Dial)?.let(::pad)
        )
    }

    /** VICE's JoyPortNDevice for [occupant]. */
    private fun viceDevice(occupant: PortOccupant): String = when (occupant) {
        is PortOccupant.Joystick -> JOYSTICK
        is PortOccupant.Device -> C64PortDevice.of(occupant.choice.index).viceDevice
        PortOccupant.Empty -> NOTHING
    }

    /** The VIC-II's 320x200 screen in VICE's full-border frames ([frameSize]), measured. */
    override val border = ScreenBorder { model -> if (c64(model).ntsc) NTSC_SCREEN else PAL_SCREEN }

    /** The core's drive light (it has one drive, 8) and its tape light. */
    override val lights = mapOf(LED_DRIVE to listOf(C64Slots.DRIVE_8.id), LED_TAPE to listOf(C64Slots.TAPE.id))

    /** Drive 8's head, the 1541's track (VICE's patch 0008): the core's drive 1. */
    override val heads = mapOf(1 to C64Slots.DRIVE_8.id)

    /**
     * The tape light is on only while PLAY is down and the motor runs
     * (vice-libretro's `uistatusbar.c`), the drive light while drive 8
     * works: loads at the datasette's and the 1541's speed. A game that
     * reads its disk during play runs flat out and silent then too.
     */
    override val fastLoading = CoreFastLoading.FlatOutWhileLit(setOf(LED_TAPE, LED_DRIVE))

    /** Its reset runs the start's command line again: the game's first media, whatever is in the drives now. */
    override val resetStartsMedia = false

    /** VICE opens a read-only disk write-protected, and the 1541 answers a write with 26, WRITE PROTECT ON. */
    override val writeProtectable = setOf(C64Slots.DRIVE_8.id)

    override fun speedLimits(model: MachineModel): IntRange = model.speeds.presets.let { it.first()..it.last() }

    override fun frameSize(model: MachineModel): FrameSize =
        if (c64(model).ntsc) FrameSize(384, 247) else FrameSize(384, 272)

    override val textScreen: CoreTextScreen get() = C64TextScreen

    /**
     * The datasette: VICE hands it over (tools/patches/vice-libretro/0007). A
     * recording (.tap) goes into it during play, as a cassette does; a .t64 is
     * the programs taken off a tape, which only a start loads.
     */
    override val tapeDeck = CoreTapeDeck(C64Slots.TAPE.id, C64Slots.TAPE_RECORDINGS)

    /** VIEW → VIDEO's palettes ([C64Palette]), which VICE changes during play. */
    override val videoModes = CoreVideoModes { model, mode ->
        val palette = mode as? C64Palette ?: error("${mode.label} isn't one of the C64's palettes")
        mapOf(PALETTE to palette.coreValue(c64(model)))
    }

    /** A TV's PAL or NTSC pixel, as VICE has it (libretro-core.c's retro_get_aspect_ratio). */
    override fun pixelAspect(model: MachineModel): Float = if (c64(model).ntsc) NTSC_PIXEL else PAL_PIXEL

    override fun game(start: EngineStart, folders: CoreFolders): GamePlan {
        val model = c64(start.model)
        val needed = C64Roms.catalog.requiredFor(model, start.media.keys)
        val roms = start.romDirectory?.let(::File) ?: return missingRom(needed.first())
        // The app checked them before the start (BootRoms); here they need only be there.
        needed.firstOrNull { !File(roms, it.canonicalName).isFile }?.let { return missingRom(it) }

        val slots = InSlots(start.media, C64Start.of(start.familyStart))
        slots.problem()?.let { return GamePlan.CantStart(StartProblem.Failed(it)) }
        val content = File(folders.game, GAME_FILE).apply { writeText(slots.m3u(model)) }

        // Drive 8 can take a disk during play: its ROM goes in too when the folder has it.
        val forPlay = slots.swap?.let { C64Roms.catalog.requiredFor(model, setOf(it.slot)) }.orEmpty()
            .filter { File(roms, it.canonicalName).isFile }
        val system = File(folders.game, SYSTEM_FOLDER)
        for (rom in (needed + forPlay).distinct()) {
            File(roms, rom.canonicalName).copyTo(system.resolve("${C64Roms.placeOf(rom)}/${rom.canonicalName}"))
        }
        val keyboard = try {
            C64RomKeyboard.read(roms)
        } catch (notRoms: IllegalArgumentException) {
            return GamePlan.CantStart(StartProblem.Failed("The C64's KERNAL or character ROM doesn't look right: ${notRoms.message}"))
        }
        return GamePlan.Ready(LibretroGame(content.path, OPTIONS, system.path, slots.swap), keyboard)
    }

    /**
     * A zip's or a gz's disk, unpacked ([PackedDisks]): VICE opens a zip with
     * an `unzip` it runs, which Android hasn't, and a `.gz` into a copy of
     * its own, where a SAVE is answered OK and then lost (C64GzWriteProtectTest).
     * Read-only, so the C64 sees it write-protected: 26, WRITE PROTECT ON. A
     * `.nib` as it is: VICE runs it from a read-only copy (patch 0009), so it
     * stays write-protected too ([C64NibblerDump.STAYS_PROTECTED]).
     */
    override fun coreFile(slot: SlotId, path: String, folder: File): CoreFile =
        if (fileExtension(path) == C64NibblerDump.EXTENSION) CoreFile(path, staysProtected = C64NibblerDump.STAYS_PROTECTED)
        else PACKED.coreFile(path, C64Slots.ALL.first { it.id == slot }, folder)

    private fun c64(model: MachineModel): C64Model =
        model as? C64Model ?: error("${model.fullName} isn't a C64")

    private fun missingRom(rom: RomSpec) = GamePlan.CantStart(StartProblem.MissingRom(listOf(rom.canonicalName)))

    /** What a start put in drive 8, the program slot, the tape deck and the cartridge port, as the core's game. */
    private class InSlots(media: Map<SlotId, String>, private val run: C64Start?) {
        private val disk = media[C64Slots.DRIVE_8.id]
        private val program = media[C64Slots.PROGRAM.id]
        private val tape = media[C64Slots.TAPE.id]
        private val cartridge = media[C64Slots.CARTRIDGE.id]

        /** Drive 8's disk, with START A PROGRAM's file after it. */
        private val namedDisk = disk?.let { path -> run?.let { "$path:${loadName(it.file)}" } ?: path }

        /**
         * A cartridge starts itself. Without one, START A PROGRAM starts drive
         * 8's program it names; otherwise the program does, else drive 8, else the tape.
         */
        private val starts = when {
            cartridge != null -> null
            run != null -> disk
            else -> program ?: disk ?: tape
        }

        /** What starts, on the command line. */
        private val startArgument = if (starts == disk) namedDisk ?: disk else starts

        private val programStarts = program != null && starts == program

        /**
         * Drive 8's disk when the program starts: the core starts a disk it's
         * given with the game in place of the command line's program
         * (libretro-core.c's update_from_vice), so the disk goes in once the
         * core has loaded, before the C64 is up to run the program.
         */
        private val diskAfterLoad = disk.takeIf { programStarts }

        /** Drive 8's disk on the command line: one that doesn't start, nor go in after the core loads. */
        private val diskByCommand = disk.takeUnless { it == starts || programStarts }

        /** Drive 8's disk: given anything else, the core's list puts it in the cartridge port, and taking it out resets the C64. */
        private val list = listOfNotNull(namedDisk.takeUnless { programStarts })

        /**
         * Drive 8 swaps when the core's list is its disks. Given an empty one,
         * the core lists the cartridge or the tape itself, and a disk swapped
         * in would take that out (a cartridge's going resets the C64).
         */
        val swap = MediaSwap(C64Slots.DRIVE_8.id, C64Slots.DISKS, diskAfterLoad)
            .takeIf { list.isNotEmpty() || (cartridge == null && tape == null) }

        /** Why the core can't start these, or null. */
        fun problem(): String? {
            listOfNotNull(disk, tape, cartridge).firstOrNull { '"' in it }?.let { path ->
                return "The C64 can't open ${File(path).name} because its file name contains \"."
            }
            if ((program != null || run != null) && cartridge != null) {
                return "A program can't start while a cartridge is in. Take the cartridge out to run it."
            }
            if (diskAfterLoad != null && tape != null) {
                return "A program can't start with both a disk and a tape in. Take one of them out."
            }
            if (run != null && disk == null) {
                return "${run.title} is on a disk, but drive 8 is empty."
            }
            return null
        }

        /** The `#COMMAND:` line, a bare file name the one that starts, then the list. */
        fun m3u(model: C64Model): String {
            val command = buildList {
                add("-model ${model.viceModel}")
                if (cartridge != null) add("-cartcrt ${quoted(cartridge)}")
                if (tape != null && tape != starts) add("-1 ${quoted(tape)}")
                if (diskByCommand != null) add("-8 ${quoted(diskByCommand)}")
                if (startArgument != null) add(quoted(startArgument))
            }
            return (listOf("#COMMAND:" + command.joinToString(" ")) + list).joinToString("\n", postfix = "\n")
        }

        private fun quoted(path: String) = "\"$path\""

        /**
         * [name], as [D64Directory] shows it, in the ASCII the core turns back
         * into the C64's: capitals as unshifted letters (lower case), `£ ↑ ←`
         * as `\ ^ _`. The core types the name into `LOAD"NAME",8,1`, so what
         * would end the command or mean something to the 1541 (`" , : * =`),
         * a `$` (the core reads `$41` as a byte), and any character the C64
         * can't be given this way go as `?`, the 1541's any one character.
         */
        private fun loadName(name: String) = name.map { c ->
            when (c) {
                in 'A'..'Z' -> c.lowercaseChar()
                '£' -> '\\'
                '↑' -> '^'
                '←' -> '_'
                '"', ',', ':', '*', '=', '$' -> '?'
                in ' '..'@', '[', ']' -> c
                else -> '?'
            }
        }.joinToString("")
    }

    companion object {
        const val CORE_LIBRARY = "libvice_x64sc_libretro_android.so"
        const val GAME_FILE = "game.m3u"
        const val SYSTEM_FOLDER = "system"

        /** VICE opens no zips here ([coreFile]). */
        private val PACKED = PackedDisks(C64Model.TERMS)

        // libretro-core.h's RETRO_LED_DRIVE and RETRO_LED_TAPE.
        private const val LED_DRIVE = 1
        private const val LED_TAPE = 2

        private val PAL_SCREEN = FrameCrop(left = 32, top = 35, right = 32, bottom = 37)
        private val NTSC_SCREEN = FrameCrop(left = 32, top = 23, right = 32, bottom = 24)
        private const val PAL_PIXEL = 0.93650794f
        private const val NTSC_PIXEL = 0.75f

        /**
         * The 1541's motor and head sounds, as `vice_drive_sound_emulation` takes
         * them: "disabled", or a volume from "5%" to "100%" in steps of 5 (the
         * core's own default is "20%"). Off: not a setting of the app's.
         */
        private const val DRIVE_SOUND = "disabled"

        /** Nothing of a user's own VICE setup leaks in, the whole border is drawn, and the drive sounds as [DRIVE_SOUND] says. */
        val OPTIONS = mapOf(
            "vice_read_vicerc" to "disabled",
            "vice_crop" to "disabled",
            "vice_drive_sound_emulation" to DRIVE_SOUND
        )

        private const val PALETTE = "vice_external_palette"
        private const val JOYPORT = "vice_joyport"
        private const val PADDLES_INPUT = "vice_paddles_input"
        private const val PADDLES_ON_STICK = "analog"
        // VICE's JoyPortNDevice numbers (joyport.h's JOYPORT_ID_NONE, JOYPORT_ID_JOYSTICK).
        private const val NOTHING = "0"
        private const val JOYSTICK = "1"
        /** CONTROL PORT 2: RetroPad 0's port without a device. */
        private const val DEFAULT_CORE_PORT = 1
    }
}
