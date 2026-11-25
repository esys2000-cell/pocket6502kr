package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.ControlPortHardware
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSpeeds
import com.rainbowdev.pocket.core.MachineTerms
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelFamily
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
    /** The machine atari800 builds for it. */
    val core: AtariCoreModel,
    /** The TV it was made for. */
    val tv: AtariTv
) : MachineModel {
    XL_800(80, AtariCoreModel.XL_800, AtariTv.PAL),
    XE_130(81, AtariCoreModel.XE_130, AtariTv.PAL),
    ORIGINAL_800(82, AtariCoreModel.ORIGINAL_800, AtariTv.PAL),
    XL_800_NTSC(83, AtariCoreModel.XL_800, AtariTv.NTSC),
    XE_130_NTSC(84, AtariCoreModel.XE_130, AtariTv.NTSC),
    ORIGINAL_800_NTSC(85, AtariCoreModel.ORIGINAL_800, AtariTv.NTSC);

    /** "800XL", "800XL NTSC". */
    override val label: String get() = core.label + tv.labelSuffix
    override val fullName: String get() = core.fullName + tv.labelSuffix
    override val controlPorts: ControlPortHardware get() = core.ports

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
    /** Its tapes ([AtariMachine.fastLoading]). */
    override val loadsFast: Boolean get() = true
    override val soundCard: SoundCard? get() = null
    override val mouse: MouseHardware? get() = null
    /** A DOS 2 disk's programs, taken off the disk and run ([AtariDosPrograms]). */
    override val startsPrograms: Boolean get() = true

    /** A catalog names the machine, not its TV: "130XE" for both 130XEs. */
    override val catalogName: String get() = core.label

    /** The TV standard: a catalog's model keeps the player's. */
    override val variant: String get() = tv.name

    companion object {
        val TERMS = MachineTerms(machine = "Atari", machineInFull = "Atari 8-bit")

        /** Multiples of the Atari's own clock, as the other machines'. */
        val SPEEDS = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent_atari", MachineSpeeds::multiple)

        /** One group: every Atari game runs on the model last used. */
        val FAMILY = ModelFamily("atari", "ATARI 8-BIT", settingKey = "atari_model")
        val GROUP = ModelGroup("atari", "ATARI 8-BIT", tag = "ATARI", family = FAMILY)

        /** The first model: the 130XE runs every 800XL game and the 128K ones too (A-b). */
        val DEFAULT = XE_130

        private val BOOT_ORDER = listOf(AtariSlots.CARTRIDGE, AtariSlots.PROGRAM, AtariSlots.D1, AtariSlots.TAPE)

        /** The models atari800 builds as [core], one for each TV. */
        fun on(core: AtariCoreModel): Set<AtariModel> = entries.filterTo(mutableSetOf()) { it.core == core }

        /** SYS → MODEL's models. Profiles keep Pocket6502's one format name (SHARED_MODULES_DESIGN.md 6). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")
    }
}
