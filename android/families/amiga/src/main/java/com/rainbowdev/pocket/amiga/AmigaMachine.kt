package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.ControlPorts
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.libretro.CoreFastLoading
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.libretro.CoreFolders
import com.rainbowdev.pocket.libretro.CorePorts
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.libretro.LibretroGame
import com.rainbowdev.pocket.libretro.LibretroMachine
import com.rainbowdev.pocket.libretro.MediaSwap
import com.rainbowdev.pocket.libretro.CoreReportsScreen
import java.io.File

/**
 * PUAE's Amiga for the libretro engine (SHARED_MODULES_DESIGN.md 17.2).
 *
 * The core loads an `.m3u` of DF0's disk, then DF1's: PUAE puts each in
 * its drive, and swaps DF0's during play. Each model gets its own
 * Kickstart, copied into the core's system folder under the name PUAE
 * looks for ([AmigaCoreModel.kickstart]); a model is never started without
 * it. The host keeps the time, as for the other cores, at the model's TV's
 * frames a second ([AmigaTv]); FAST LOADING is PUAE's turbo floppy
 * ([fastLoading]).
 */
class AmigaMachine(
    /** The core: the library packed in the app, or the PC tests' build of it. */
    override val coreLibrary: String = CORE_LIBRARY
) : LibretroMachine {
    /** The mouse and the joystick go in either control port (SYS → CONTROL PORTS). */
    override val wiresControlPorts: Boolean get() = true

    /**
     * The Amiga's two ports as PUAE has them: the mouse is libretro's, in
     * port 1 ([AmigaPortDevice.MOUSE] fits no other); a joystick is a
     * RetroPad, pad 0 in port 2 and pad 1 in port 1 (`puae_joyport_order`
     * 1234), and a stick moved in port 1 takes it from the mouse, as
     * plugging one in did.
     */
    override fun ports(ports: ControlPorts?): CorePorts {
        val wired = ports ?: AmigaPorts.PORTS.default
        val occupants = List(PORTS) { port -> wired.occupants.getOrElse(port) { PortOccupant.Empty } }
        val mouse = occupants.firstNotNullOfOrNull { it as? PortOccupant.Device }
        return CorePorts(
            options = mapOf(PHYSICAL_MOUSE to if (mouse != null) ENABLED else DISABLED),
            joystickPads = occupants.mapIndexed { port, occupant -> if (occupant is PortOccupant.Joystick) PADS[port] else null },
            mouseButtons = mouse?.let { AmigaPortDevice.of(it.choice.index).buttons } ?: 0
        )
    }

    /**
     * PUAE always hands over its whole frame, the screen where a TV showed it
     * ([OPTIONS]: no crop, no automatic positions), and reports where each
     * game's display window is in it (our patch 0002). VIEW → BORDER off,
     * the app crops each frame to that window (Speedball 2's intro: 688 ×
     * 440), settled so it doesn't shake, and fits it in a picture area of
     * the model's standard screen's shape ([AmigaTv.standardScreen]), so the
     * area never changes size. A crop the app makes, it shows at once, the
     * Amiga paused under VIEW's menu or not (AmigaBorderTest).
     */
    override val border = CoreReportsScreen { model -> amiga(model).tv.standardScreen }

    /** Each drive's light (PUAE's RETRO_LED_DRIVE0 and 1): on while its motor runs. */
    override val lights = mapOf(LED_DF0 to listOf(AmigaSlots.DF0.id), LED_DF1 to listOf(AmigaSlots.DF1.id))

    /** Each drive's head, its cylinder and side (PUAE's patch 0001): the core's drives 1 and 2. */
    override val heads = mapOf(1 to AmigaSlots.DF0.id, 2 to AmigaSlots.DF1.id)

    /**
     * PUAE's turbo floppy (`puae_floppy_speed` 0: the disk without its
     * rotation, read at once), not the host running flat out while the drive
     * light is on: the light is the motor's, and many games and demos keep
     * it running while they play, which would run them flat out too.
     */
    override val fastLoading = CoreFastLoading.ByOptions(
        on = mapOf(FLOPPY_SPEED to TURBO_FLOPPY),
        off = mapOf(FLOPPY_SPEED to REAL_FLOPPY)
    )

    /** A read-only `.adf` makes the Amiga's writes fail with trackdisk's 28, write-protected, as the tab did. */
    override val writeProtectable = setOf(AmigaSlots.DF0.id, AmigaSlots.DF1.id)

    /** A packed disk goes in read-only and stays write-protected ([AmigaPackedDisks]). */
    override fun coreFile(slot: SlotId, path: String, folder: File): CoreFile =
        AmigaPackedDisks.coreFile(path, AmigaSlots.ALL.first { it.id == slot }, folder)

    /** RESET and BOOT start a new Amiga, the list's disk in DF0 again. */
    override val resetStartsMedia = false

    override fun speedLimits(model: MachineModel): IntRange = model.speeds.presets.let { it.first()..it.last() }

    /** PUAE's whole frame for the model's TV, overscan and all: always this size. */
    override fun frameSize(model: MachineModel): FrameSize = amiga(model).tv.frame

    /** The standard screen filled a TV's 4:3, PAL's or NTSC's. */
    override fun pixelAspect(model: MachineModel): Float =
        amiga(model).tv.standardScreen.let { DISPLAY_ASPECT * it.height / it.width }

    override fun game(start: EngineStart, folders: CoreFolders): GamePlan {
        val model = amiga(start.model)
        val system = File(folders.game, SYSTEM_FOLDER).apply { mkdirs() }
        if (!copyKickstart(model, start.romDirectory, system)) {
            return GamePlan.CantStart(StartProblem.Failed("The ${model.fullName} needs its Kickstart. Add it in SYS → ROMS."))
        }
        val hd = start.media[AmigaSlots.HD.id]
        val df0 = start.media[AmigaSlots.DF0.id]
        val df1 = start.media[AmigaSlots.DF1.id]
        if (hd == null && df1 != null && df0 == null) return GamePlan.CantStart(StartProblem.Failed(DF1_NEEDS_DF0))
        if (hd != null) {
            val whdload = AmigaWhdload(File(checkNotNull(start.romDirectory) { "the Amiga's ROMs are the player's" }))
            val program = AmigaWhdloadStart.of(start.familyStart)?.program
            val prepared = whdload.prepare(File(hd), program, AmigaWhdload.Folders(saves = folders.saves, system = system))
            if (prepared is AmigaWhdload.Prepared.CantStart) return GamePlan.CantStart(StartProblem.Failed(prepared.problem))
        }
        // The WHDLoad game first, which PUAE boots (DH0), then the floppies in their drives.
        val list = File(folders.game, GAME_FILE).apply { writeText(listOfNotNull(hd, df0, df1).joinToString("") { "$it\n" }) }
        return GamePlan.Ready(LibretroGame(list.path, options(model), system.path, MediaSwap(AmigaSlots.DF0.id, AmigaSlots.DISKS)), AmigaStartKeyboard)
    }

    /**
     * [model]'s own Kickstart, the ROM folder's copy (checked on import), into
     * the core's [system] folder under the name PUAE looks for with the model
     * ([AmigaCoreModel.kickstart]); false when there's none. Only the model's
     * own: a Kickstart for another CPU stops the machine.
     */
    private fun copyKickstart(model: AmigaModel, roms: String?, system: File): Boolean {
        val rom = AmigaRoms.kickstart(model.core)
        val copy = roms?.let { File(it, rom.canonicalName) }?.takeIf { it.isFile } ?: return false
        copy.copyTo(File(system, model.core.kickstart), overwrite = true)
        return true
    }

    /** Every start's options ([OPTIONS]), and [model]'s: the machine PUAE builds and the TV it was made for. */
    internal fun options(model: AmigaModel): Map<String, String> =
        OPTIONS + mapOf(MODEL to model.core.value, VIDEO_STANDARD to model.tv.coreValue)

    private fun amiga(model: MachineModel): AmigaModel =
        model as? AmigaModel ?: error("${model.fullName} isn't an Amiga")

    companion object {
        const val CORE_LIBRARY = "libpuae_libretro_android.so"
        const val GAME_FILE = "game.m3u"
        const val SYSTEM_FOLDER = "system"

        /** The Amiga's two control ports. */
        private const val PORTS = 2
        /** The RetroPad each port's joystick is, port 1 first. */
        private val PADS = listOf(1, 0)
        private const val PHYSICAL_MOUSE = "puae_physicalmouse"
        private const val ENABLED = "enabled"
        private const val DISABLED = "disabled"

        /** PUAE's RETRO_LED_DRIVE0 and RETRO_LED_DRIVE1. */
        private const val LED_DF0 = 3
        private const val LED_DF1 = 4

        /**
         * PUAE fills the drives from its list in order (`puae_floppy_multidrive`):
         * DF1's disk only with one in DF0, from which the Amiga starts.
         */
        const val DF1_NEEDS_DF0 = "The Amiga starts from DF0. Put a disk in DF0 as well as DF1."
        private const val FLOPPY_SPEED = "puae_floppy_speed"
        /** A floppy at 300 RPM, as the Amiga's turned. */
        private const val REAL_FLOPPY = "100"
        /** PUAE's turbo: no rotation, every read at once. */
        private const val TURBO_FLOPPY = "0"

        private const val DISPLAY_ASPECT = 4f / 3f

        private const val MODEL = "puae_model"
        private const val VIDEO_STANDARD = "puae_video_standard"
        /** PUAE's floppy volume is 100 less the percent: 100 is silent. */
        private const val FLOPPY_SILENT = "100"
        /** PUAE's "no key" for a hotkey. */
        private const val NO_HOTKEY = "---"

        /**
         * Every start, whatever the model ([options] adds its own): its
         * Kickstart, by the name PUAE gives the model (`auto`: unset, it looks
         * for none and starts AROS); a WHDLoad game in HD booted from the
         * folder [AmigaWhdload] builds; hires with lines doubled, whatever a
         * screen asks, and the whole frame where a TV showed it, uncropped
         * and unmoved (VIEW → BORDER's crop is the app's: [border]); no drive clicks
         * (PUAE's emulated floppy noise, 20% by default:
         * `puae_floppy_sound` 100 is silent, the user's choice); each disk of
         * the list in its own drive (DF0's, then DF1's); no status bar drawn
         * into the picture; and none of the core's hotkeys on a physical
         * keyboard (Right Ctrl would swap the joystick and the mouse, F12 show
         * the status bar): the app's screen is the app's. The RetroPad sends
         * only the stick and fire, so its buttons' own jobs (SELECT's
         * keyboard) never come up.
         */
        private val OPTIONS = mapOf(
            "puae_kickstart" to "auto",
            "puae_use_whdload" to "enabled",
            "puae_video_resolution" to "hires",
            "puae_video_vresolution" to "double",
            "puae_crop" to "disabled",
            "puae_vertical_pos" to "0",
            "puae_horizontal_pos" to "0",
            "puae_floppy_sound" to FLOPPY_SILENT,
            "puae_floppy_multidrive" to "enabled",
            "puae_statusbar_startup" to "disabled",
            "puae_statusbar_messages" to "disabled",
            "puae_mapper_mouse_toggle" to NO_HOTKEY,
            "puae_mapper_statusbar" to NO_HOTKEY
        )
    }
}
