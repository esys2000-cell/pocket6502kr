package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.fileExtension
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.libretro.CorePorts
import com.rainbowdev.pocket.libretro.CoreTapeDeck
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LibretroMachine
import com.rainbowdev.pocket.libretro.MediaSwap
import com.rainbowdev.pocket.libretro.ScreenBorder
import com.rainbowdev.pocket.libretro.TypedStart
import com.rainbowdev.pocket.libretro.ZippedDisks
import java.io.File

/**
 * libretro-atari800's Atari 8-bit for the libretro engine (SHARED_MODULES_DESIGN.md 15.11).
 *
 * The core loads one file. A cartridge or a program is that file, and D1's
 * disk goes in once the core has loaded ([MediaSwap.inAfterLoad]); with
 * neither, it's an `.m3u` of D1's disk, the core's list of disks to swap,
 * or of nothing, which starts the Atari bare (patch 0003); a tape is the
 * file itself. BASIC is in only when the Atari starts bare (A-c), or for
 * START A PROGRAM's BASIC program ([AtariProgramStart.Basic]). The OS
 * and BASIC are Atari's own when the player's ROM folder has them
 * ([AtariRoms]), else the core's AltirraOS and Altirra BASIC.
 */
class AtariMachine(
    /** The core: the library packed in the app, or the PC tests' build of it. */
    override val coreLibrary: String = CORE_LIBRARY
) : LibretroMachine {
    /** The stick and the paddles go in any controller port (SYS → CONTROLLER PORTS). */
    override val wiresControlPorts: Boolean get() = true

    /**
     * The core's four ports, the controller ports, each the RetroPad of the
     * same number: the stick drives the port it's in, and the dial the
     * paddles' port, whose `atari800_portN_device` says paddles are in
     * (patch 0010); every other port's says joystick, which with no pad
     * driving it reads as an empty port does. The XL's and XE's ports 3 and
     * 4 don't exist, so they're always empty; with no ports given, the
     * stick is in port 1.
     */
    override fun ports(ports: ControlPorts?): CorePorts {
        val wired = ports ?: AtariModel.DEFAULT.controlPorts.default
        val occupants = List(CORE_PORTS) { port -> wired.occupants.getOrElse(port) { PortOccupant.Empty } }
        return CorePorts(
            options = occupants.mapIndexed { port, occupant -> "atari800_port${port + 1}_device" to coreDevice(occupant) }.toMap(),
            joystickPads = occupants.mapIndexed { port, occupant -> if (occupant is PortOccupant.Joystick) port else null },
            dialPad = wired.portOf(PortInput.Dial)
        )
    }

    /** The core's device for [occupant]: a device's own, else a joystick's. */
    private fun coreDevice(occupant: PortOccupant): String =
        (occupant as? PortOccupant.Device)?.let { AtariPortDevice.of(it.choice.index).coreDevice } ?: JOYSTICK

    /** None to hide ([AtariModel.hasBorder]): a game draws as much of the Atari's screen as it likes. */
    override val border: ScreenBorder? = null

    /** The core's one light, the tape's (patch 0002): it has no drive light. */
    override val lights = mapOf(LED_TAPE to listOf(AtariSlots.TAPE.id))

    /** The tape light is on while the tape plays: a tape loads at the recorder's speed. */
    override val loadingLights = setOf(LED_TAPE)

    /**
     * The tape recorder's keys and counter (patch 0008), every tape going in
     * during play. A start with a tape presses PLAY; the Atari runs the
     * recorder's motor, for winding too, as on the 410 and 1010.
     */
    override val tapeDeck = CoreTapeDeck(AtariSlots.TAPE.id, AtariSlots.TAPES)

    /**
     * Its reset switches the Atari off and on with D1's disk and the
     * cartridge as they are now (patches 0004 and 0011); a program or tape,
     * which only a start puts in, starts again from its file.
     */
    override val resetStartsMedia = true

    /** INPUT → WORDS: the text ANTIC draws, read through the core's memory map (patch 0007). */
    override val textScreen get() = AtariTextScreen

    /** The core opens a read-only disk write-protected (atari800's `SIO_Mount`), afresh at each insert. */
    override val writeProtectable = setOf(AtariSlots.D1.id)

    override fun speedLimits(model: MachineModel): IntRange = model.speeds.presets.let { it.first()..it.last() }

    /** The Atari's whole screen as a TV showed it, 336×240 (`atari800_resolution`; atari800's `screen.h`), PAL or NTSC. */
    override fun frameSize(model: MachineModel): FrameSize = FRAME

    /** The core shows every frame at 4:3 (`retro_get_system_av_info`). */
    override fun pixelAspect(model: MachineModel): Float = DISPLAY_ASPECT * FRAME.height / FRAME.width

    override fun game(start: EngineStart, folder: File): GamePlan {
        val model = atari(start.model)
        // START A PROGRAM: its file on D1's disk, started as AtariProgramStart says, the disk staying in D1.
        val run = AtariStart.of(start.familyStart)?.let { run ->
            programStart(start.media[AtariSlots.D1.id], run)
                ?: return GamePlan.CantStart(StartProblem.Failed("${run.title} (${run.file}) can't be started from the disk in D1."))
        }
        val started = (run as? AtariProgramStart.WithoutDos)?.let { File(folder, STARTED_PROGRAM).apply { writeBytes(it.program) } }
        val slots = InSlots(start.media, started, basic = run is AtariProgramStart.Basic)
        slots.problem()?.let { return GamePlan.CantStart(StartProblem.Failed(it)) }
        val system = File(folder, SYSTEM_FOLDER).apply { mkdirs() }
        start.romDirectory?.let { roms -> copyOwnRoms(File(roms), system, start.romChoice) }
        val options = OPTIONS + model.options() + slots.options()
        val sectorReads = when (run) {
            is AtariProgramStart.ThroughDos -> run.sectors
            is AtariProgramStart.Basic -> run.sectors
            is AtariProgramStart.WithoutDos, null -> emptyList()
        }
        val typed = (run as? AtariProgramStart.Basic)?.let { TypedStart(BASIC_READY, runCommand(it.file)) }
        return GamePlan.Ready(LibretroGame(slots.content(folder).path, options, system.path, slots.swap, sectorReads), AtariStartKeyboard, typed)
    }

    /** A zip's disk, unpacked and write-protected ([ZippedDisks]): the core opens no zips. */
    override fun coreFile(slot: SlotId, path: String, folder: File): CoreFile =
        ZIPPED.coreFile(path, AtariSlots.ALL.first { it.id == slot }, folder)

    /**
     * The player's own Atari ROMs, those in [roms] (the ROM folder's copies,
     * each checked on import), into the core's [system] folder: the core
     * takes each model's own from there by its checksum, its options at
     * `auto`, and AltirraOS and Altirra BASIC when none is there. A game
     * started on the AltirraOS ([os]) gets none of Atari's OS ROMs, so the
     * core falls back to it; BASIC is Atari's whatever the OS.
     */
    private fun copyOwnRoms(roms: File, system: File, os: RomChoice?) {
        for (rom in AtariRoms.catalog.specs.filterNot { os == AtariOs.ALTIRRA && it.choice == AtariOs.ATARI }) {
            File(roms, rom.canonicalName).takeIf { it.isFile }?.copyTo(File(system, rom.canonicalName))
        }
    }

    /**
     * How START A PROGRAM's [run] starts its file on [disk] (D1's working
     * copy); null when D1 is empty, or the disk hasn't that file, or it
     * can't be started.
     */
    private fun programStart(disk: String?, run: AtariStart): AtariProgramStart? {
        val file = disk?.let(::File)?.takeIf { it.isFile } ?: return null
        val image = AtariDiskImage.of(file.name, file.readBytes()) ?: return null
        val entry = AtariDos.entries(image)?.firstOrNull { it.name == run.file } ?: return null
        return AtariProgramStart.of(image, AtariDosStart.of(image), entry)
    }

    /** BASIC's `RUN "D:FILE.BAS"` and RETURN, in the bytes the Atari's keyboard types (ATASCII). */
    private fun runCommand(file: String): ByteArray =
        "RUN \"D:$file\"".toByteArray(Charsets.US_ASCII) + AtariKeyTable.EOL.toByte()

    private fun atari(model: MachineModel): AtariModel =
        model as? AtariModel ?: error("${model.fullName} isn't an Atari")

    /** The model's machine and its TV. */
    private fun AtariModel.options() = mapOf(SYSTEM to system, TV to if (ntsc) NTSC else PAL)

    /**
     * What a start put in D1, the program slot, the tape recorder and the
     * cartridge slot, as the core's game; [started] is START A PROGRAM's,
     * taken off D1's disk, which runs instead of the program slot's; with
     * [basic], START A PROGRAM's program is BASIC's, which needs it in.
     */
    private class InSlots(media: Map<SlotId, String>, started: File?, private val basic: Boolean) {
        private val disk = media[AtariSlots.D1.id]
        private val program = started?.path ?: media[AtariSlots.PROGRAM.id]
        private val tape = media[AtariSlots.TAPE.id]
        private val cartridge = media[AtariSlots.CARTRIDGE.id]

        /** What the core loads itself, which starts the Atari: the cartridge, else the program; else D1's list. */
        private val loaded = cartridge ?: program

        /** Nothing in at all: the Atari starts at BASIC's prompt (A-c). */
        private val bare = disk == null && program == null && tape == null && cartridge == null

        /**
         * D1 swaps during play unless a tape is the core's game: the core's
         * one list holds the tape then, and a disk put in would take it out.
         */
        val swap = MediaSwap(AtariSlots.D1.id, AtariSlots.DISKS, inAfterLoad = disk.takeIf { loaded != null })
            .takeIf { tape == null }

        /** Why the core can't start these, or null. */
        fun problem(): String? = when {
            cartridge != null && program != null ->
                "A program doesn't start with a cartridge in. Take the cartridge out to run it."
            tape != null && cartridge != null -> "A tape doesn't load with a cartridge in. Take the cartridge out to load it."
            tape != null && program != null -> "A tape doesn't load with a program in. Take the program out to load it."
            tape != null && disk != null -> "A tape loads with D1 empty. Take the disk out to load it."
            else -> null
        }

        /** The file the core loads, written in [folder] when it's a list. */
        fun content(folder: File): File = when {
            loaded != null -> File(loaded)
            tape != null -> File(tape)
            else -> File(folder, GAME_FILE).apply { writeText(listOfNotNull(disk).joinToString("") { "$it\n" }) }
        }

        /**
         * BASIC (in when the Atari starts bare, or for a BASIC program), and
         * how the core reads its drive: a tape needs the core's
         * START held at power-on and the tape at its own speed (its fast
         * loading misses AltirraOS's 800XL tape boot); a copy-protected `.atx`
         * needs the drive's own timing.
         */
        fun options(): Map<String, String> {
            val atOwnSpeed = tape != null || disk?.let(::fileExtension) == COPY_PROTECTED
            return mapOf(
                INTERNAL_BASIC to on(bare || basic),
                CASSETTE_BOOT to on(tape != null),
                SIO_ACCELERATION to on(!atOwnSpeed)
            )
        }

        private fun on(enabled: Boolean) = if (enabled) ENABLED else DISABLED
    }

    companion object {
        const val CORE_LIBRARY = "libatari800_libretro_android.so"
        const val GAME_FILE = "game.m3u"
        /** START A PROGRAM's program, as taken off the disk. */
        const val STARTED_PROGRAM = "started.xex"
        const val SYSTEM_FOLDER = "system"
        /** What Atari BASIC (and Altirra BASIC) says when it's ready for a command. */
        const val BASIC_READY = "READY"

        private val ZIPPED = ZippedDisks(AtariModel.TERMS)

        /** The core's joystick ports, whatever the model has (`MXjoy[4]`). */
        private const val CORE_PORTS = 4
        /** `atari800_portN_device` for a port with a joystick in, or nothing (patch 0010). */
        private const val JOYSTICK = "joystick"
        /** A copy-protected disk, read at the drive's own timing. */
        private const val COPY_PROTECTED = "atx"

        /** The core's RETRO_LED_TAPE (patch 0002). */
        private const val LED_TAPE = 0

        /** The Atari's whole screen, as a TV showed it: what the core draws, from the display list's first scanline. */
        internal val FRAME = FrameSize(336, 240)
        private const val DISPLAY_ASPECT = 4f / 3f

        private const val SYSTEM = "atari800_system"
        private const val TV = "atari800_ntscpal"
        private const val NTSC = "NTSC"
        private const val PAL = "PAL"
        private const val INTERNAL_BASIC = "atari800_internalbasic"
        private const val CASSETTE_BOOT = "atari800_cassboot"
        private const val SIO_ACCELERATION = "atari800_sioaccel"
        private const val AUTO = "auto"
        private const val ENABLED = "enabled"
        private const val DISABLED = "disabled"

        /**
         * Every start: the Atari's whole screen ([FRAME]); the OS and BASIC
         * chosen by the core (`auto`: the player's own in the system folder,
         * else AltirraOS and Altirra BASIC; never a revision of ours, as a
         * missing one leaves no OS at all); no lights drawn into the picture;
         * the keyboard read by polling (its callback loses SHIFT and CTRL);
         * no atari800.cfg of a user's own.
         */
        val OPTIONS = mapOf(
            "atari800_resolution" to "${FRAME.width}x${FRAME.height}",
            "atari800_os_xl" to AUTO,
            "atari800_os_800" to AUTO,
            "atari800_basic_version" to AUTO,
            "atari800_show_diskled" to DISABLED,
            "atari800_show_1200leds" to DISABLED,
            "atari800_keyboard" to "poll",
            "atari800_cfg" to DISABLED
        )
    }
}
