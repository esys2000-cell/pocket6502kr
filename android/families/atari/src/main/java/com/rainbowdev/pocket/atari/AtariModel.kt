package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.MouseHardware
import com.rainbowdev.pocket.core.SoundCard
import com.rainbowdev.pocket.core.VideoModes

/**
 * The Atari 8-bit computers atari800 runs (SHARED_MODULES_DESIGN.md 15.11,
 * A-a): the 800XL, the 130XE and the 400/800, each a European (PAL) and an
 * American (NTSC) machine. Their stored ids start at 80, clear of the
 * Apple's and the C64's.
 */
enum class AtariModel(
    override val storedId: Int,
    override val label: String,
    override val fullName: String,
    /** The machine as the core's `atari800_system` names it. */
    val system: String,
    /** An American machine: 60 fields a second. */
    val ntsc: Boolean,
    /** Its controller ports: two on the XL and XE, four on the 400/800. */
    override val controlPorts: ControlPortHardware
) : MachineModel {
    XL_800(80, "800XL", "Atari 800XL", "800XL (64K)", ntsc = false, AtariPorts.XL),
    XE_130(81, "130XE", "Atari 130XE", "130XE (128K)", ntsc = false, AtariPorts.XL),
    ORIGINAL_800(82, "400/800", "Atari 400/800", "400/800 (OS B)", ntsc = false, AtariPorts.ORIGINAL),
    XL_800_NTSC(83, "800XL NTSC", "Atari 800XL NTSC", "800XL (64K)", ntsc = true, AtariPorts.XL),
    XE_130_NTSC(84, "130XE NTSC", "Atari 130XE NTSC", "130XE (128K)", ntsc = true, AtariPorts.XL),
    ORIGINAL_800_NTSC(85, "400/800 NTSC", "Atari 400/800 NTSC", "400/800 (OS B)", ntsc = true, AtariPorts.ORIGINAL);

    override val terms: MachineTerms get() = TERMS
    override val speeds: MachineSpeeds get() = SPEEDS
    override val slots: List<MediaSlot> get() = AtariSlots.ALL
    /** A cartridge starts itself; without one, the program, else D1, else the tape ([AtariMachine]). */
    override val bootOrder: List<MediaSlot> get() = BOOT_ORDER
    override val group: ModelGroup get() = GROUP
    override val keyboard: KeyboardLayout get() = AtariKeyboard
    override val videoModes: VideoModes? get() = null
    /**
     * No border to hide: the Atari draws as many lines and as wide as each
     * game's display list says, the rest in the background colour, so its
     * whole screen is the picture ([AtariMachine.frameSize]).
     */
    override val hasBorder: Boolean get() = false
    /** Its tapes ([AtariMachine.loadingLights]). */
    override val loadsFast: Boolean get() = true
    override val soundCard: SoundCard? get() = null
    override val mouse: MouseHardware? get() = null
    /** A DOS 2 disk's programs, taken off the disk and run ([AtariDosPrograms]). */
    override val startsPrograms: Boolean get() = true

    /** A catalog names the machine, not its TV: "130XE" for both 130XEs. */
    override val catalogName: String get() = label.removeSuffix(NTSC_SUFFIX)

    /** The TV standard: a catalog's model keeps the player's. */
    override val variant: String get() = if (ntsc) "NTSC" else "PAL"

    companion object {
        val TERMS = MachineTerms(machine = "Atari", machineInFull = "Atari 8-bit")

        /** Multiples of the Atari's own clock, as the other machines'. */
        val SPEEDS = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent_atari", MachineSpeeds::multiple)

        /** One group: every Atari game runs on the model last used. */
        val GROUP = ModelGroup("atari", "ATARI 8-BIT", settingKey = "atari_model", tag = "ATARI")

        /** The first model: the 130XE runs every 800XL game and the 128K ones too (A-b). */
        val DEFAULT = XE_130

        private val BOOT_ORDER = listOf(AtariSlots.CARTRIDGE, AtariSlots.PROGRAM, AtariSlots.D1, AtariSlots.TAPE)

        /** SYS → MODEL's models. Profiles keep Pocket6502's one format name (SHARED_MODULES_DESIGN.md 6). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")

        /** The NTSC models' labels end with it ("130XE NTSC"). */
        private const val NTSC_SUFFIX = " NTSC"
    }
}
