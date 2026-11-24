package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.libretro.CorePorts
import com.rainbowdev.pocket.libretro.FramePacing
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LibretroMachine
import com.rainbowdev.pocket.libretro.MediaSwap
import com.rainbowdev.pocket.libretro.ScreenBorder
import java.io.File

/**
 * Amiberry's Amiga for the libretro engine (SHARED_MODULES_DESIGN.md 17.2).
 *
 * The core loads an `.m3u` of DF0's disk, its list of disks to swap during
 * play. Each model gets its own Kickstart, copied into the core's system
 * folder under the name the model looks for ([AmigaRoms]); a model is never
 * started without it. Amiberry keeps the Amiga's time itself
 * ([FramePacing.CORE]): FAST LOADING runs its loads flat out by telling it
 * the frontend is fast-forwarding while its drive light is on.
 */
class AmigaMachine(
    /** The core: the library packed in the app, or the PC tests' build of it. */
    override val coreLibrary: String = CORE_LIBRARY
) : LibretroMachine {
    /** The mouse and the joystick go in either control port (SYS → CONTROL PORTS). */
    override val wiresControlPorts: Boolean get() = true

    /**
     * The Amiga's two ports, port 1 the core's libretro port 0 and port 2
     * its port 1 (`amiberry_joyport_order` 12): each port's device is its
     * `amiberry_portN_device`, the joystick read from its own pad, the
     * mouse from libretro's mouse.
     */
    override fun ports(ports: ControlPorts?): CorePorts {
        val wired = ports ?: AmigaPorts.PORTS.default
        val occupants = List(PORTS) { port -> wired.occupants.getOrElse(port) { PortOccupant.Empty } }
        val mouse = occupants.firstNotNullOfOrNull { it as? PortOccupant.Device }
        return CorePorts(
            options = occupants.mapIndexed { port, occupant -> "amiberry_port${port}_device" to coreDevice(occupant) }.toMap() +
                (JOYPORT_ORDER to PORT_1_FIRST),
            joystickPads = occupants.mapIndexed { port, occupant -> if (occupant is PortOccupant.Joystick) port else null },
            mouseButtons = mouse?.let { AmigaPortDevice.of(it.choice.index).buttons } ?: 0
        )
    }

    private fun coreDevice(occupant: PortOccupant): String = when (occupant) {
        is PortOccupant.Joystick -> JOYSTICK
        is PortOccupant.Device -> AmigaPortDevice.of(occupant.choice.index).coreDevice
        PortOccupant.Empty -> NOTHING
    }

    /** None to hide: the core crops the overscan itself, to the standard screen ([OPTIONS]). */
    override val border: ScreenBorder? = null

    /** The core's drive light (RETRO_LED_DRIVES): on while a drive's motor runs. */
    override val lights = mapOf(LED_DRIVES to listOf(AmigaSlots.DF0.id))

    /** A floppy loads with the motor on: flat out with FAST LOADING. */
    override val loadingLights = setOf(LED_DRIVES)

    /** Amiberry waits inside each frame until it's due (AM-f). */
    override val framePacing: FramePacing get() = FramePacing.CORE

    /** RESET and BOOT start a new Amiga, the list's disk in DF0 again. */
    override val resetStartsMedia = false

    override fun speedLimits(model: MachineModel): IntRange = model.speeds.presets.let { it.first()..it.last() }

    /** A PAL Amiga's standard screen, in hires lines doubled: always this size, wherever a game puts its display. */
    override fun frameSize(model: MachineModel): FrameSize = FRAME

    /** The standard screen filled a TV's 4:3. */
    override fun pixelAspect(model: MachineModel): Float = DISPLAY_ASPECT * FRAME.height / FRAME.width

    override fun game(start: EngineStart, folder: File): GamePlan {
        val model = amiga(start.model)
        val system = File(folder, SYSTEM_FOLDER).apply { mkdirs() }
        if (!copyKickstart(model, start.romDirectory, system)) {
            return GamePlan.CantStart(StartProblem.Failed("The ${model.fullName} needs its Kickstart. Add it in SYS → ROMS."))
        }
        val disk = start.media[AmigaSlots.DF0.id]
        val list = File(folder, GAME_FILE).apply { writeText(listOfNotNull(disk).joinToString("") { "$it\n" }) }
        val options = OPTIONS + (MODEL to model.coreModel)
        return GamePlan.Ready(LibretroGame(list.path, options, system.path, MediaSwap(AmigaSlots.DF0.id, AmigaSlots.DISKS)), AmigaStartKeyboard)
    }

    /**
     * [model]'s own Kickstart, the ROM folder's copy (checked on import), into
     * the core's [system] folder under the name the model looks for; false
     * when there's none. Only the model's own: Amiberry takes any file of that
     * name, and a Kickstart for another CPU stops the machine.
     */
    private fun copyKickstart(model: AmigaModel, roms: String?, system: File): Boolean {
        val rom = AmigaRoms.catalog.specs.single { model in it.models }
        val copy = roms?.let { File(it, rom.canonicalName) }?.takeIf { it.isFile } ?: return false
        copy.copyTo(File(system, rom.canonicalName), overwrite = true)
        return true
    }

    private fun amiga(model: MachineModel): AmigaModel =
        model as? AmigaModel ?: error("${model.fullName} isn't an Amiga")

    companion object {
        const val CORE_LIBRARY = "libamiberry_libretro_android.so"
        const val GAME_FILE = "game.m3u"
        const val SYSTEM_FOLDER = "system"

        /** The Amiga's two control ports. */
        private const val PORTS = 2
        private const val JOYSTICK = "joystick"
        private const val NOTHING = "none"
        private const val JOYPORT_ORDER = "amiberry_joyport_order"
        /** libretro port 0 is the Amiga's port 1. */
        private const val PORT_1_FIRST = "12"

        /** The core's RETRO_LED_DRIVES. */
        private const val LED_DRIVES = 1

        /** A PAL Amiga's standard screen, 640 × 512 (`amiberry_crop_overscan` small), of the 752 × 576 Amiberry draws. */
        internal val FRAME = FrameSize(640, 512)
        private const val DISPLAY_ASPECT = 4f / 3f

        private const val MODEL = "amiberry_model"

        /**
         * Every start: PAL (AM-a); sound at 44.1 kHz, set rather than left to
         * the core's auto (on the phone it made 48 kHz's worth while saying
         * 44.1, the spike); the standard screen, 640 × 512 of the 752 × 576
         * frame, which Amiberry centres on each game's own display window
         * (a fixed crop of ours would cut Speedball 2's right edge): steady,
         * as a TV showed it, not the automatic crop, which changes size from
         * screen to screen (Speedball 2: 750 × 574 at its intro, 640 × 402 in
         * a match); no status line drawn into the picture; the core's own
         * on-screen keyboard off (the app has its own).
         */
        val OPTIONS = mapOf(
            "amiberry_video_standard" to "pal",
            "amiberry_crop_overscan" to "small",
            "amiberry_audio_rate" to "44100",
            "amiberry_statusline" to "disabled",
            "amiberry_on_screen_keyboard" to "disabled"
        )
    }
}
