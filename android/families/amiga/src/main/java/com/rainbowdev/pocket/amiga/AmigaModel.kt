package com.rainbowdev.pocket.amiga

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
 * The Amigas PUAE runs for Pocket6502 (SHARED_MODULES_DESIGN.md 17.2,
 * AM-a, AM-i): the A500 (Kickstart 1.3, OCS) and the A1200 (Kickstart 3.1,
 * AGA), each a European (PAL) machine, as most Amiga games were made for,
 * and an American (NTSC) one. Their stored ids start at 90, clear of the
 * Apple's, the C64's and the Atari's.
 */
enum class AmigaModel(
    override val storedId: Int,
    /** The machine PUAE builds for it. */
    val core: AmigaCoreModel,
    /** The TV it was made for. */
    val tv: AmigaTv
) : MachineModel {
    A500(90, AmigaCoreModel.A500, AmigaTv.PAL),
    A1200(91, AmigaCoreModel.A1200, AmigaTv.PAL),
    A500_NTSC(92, AmigaCoreModel.A500, AmigaTv.NTSC),
    A1200_NTSC(93, AmigaCoreModel.A1200, AmigaTv.NTSC);

    /** "A500", "A500 NTSC". */
    override val label: String get() = core.label + tv.labelSuffix
    override val fullName: String get() = core.fullName + tv.labelSuffix

    override val terms: MachineTerms get() = TERMS
    override val speeds: MachineSpeeds get() = SPEEDS
    override val slots: List<MediaSlot> get() = AmigaSlots.of(core)
    /** A WHDLoad game in HD before a disk in DF0: Kickstart starts from either, the hard drive first. */
    override val bootOrder: List<MediaSlot> get() = slots.filter { it.boots }.sortedBy { if (it == AmigaSlots.HD) 0 else 1 }
    override val group: ModelGroup get() = core.group
    override val keyboard: KeyboardLayout get() = AmigaKeyboard
    override val videoModes: VideoModes? get() = null
    /** The overscan round the standard screen, in its background colour: VIEW → BORDER shows or hides it ([AmigaMachine.border]). */
    override val hasBorder: Boolean get() = true
    /** Its floppies, read at once with FAST LOADING ([AmigaMachine.fastLoading]). */
    override val loadsFast: Boolean get() = true
    override val soundCard: SoundCard? get() = null
    override val controlPorts: ControlPortHardware get() = AmigaPorts.PORTS
    /** The Amiga's mouse plugs into a control port, port 1 to start with. */
    override val mouse: MouseHardware get() = MouseHardware.InControlPort
    /** START A PROGRAM starts a WHDLoad game's other slaves, where it runs WHDLoad ([AmigaWhdloadPrograms]). */
    override val startsPrograms: Boolean get() = core.runsWhdload
    /** It draws its text as graphics: WORDS can't read a word off its screen, so the picture's taps stay its mouse's. */
    override val textOnScreen: Boolean get() = false

    /** A catalog names the machine, not its TV: "A500" for both A500s. */
    override val catalogName: String get() = core.label

    /** The TV standard: a catalog's model keeps the player's. */
    override val variant: String get() = tv.name

    companion object {
        val TERMS = MachineTerms(machine = "Amiga", machineInFull = "Commodore Amiga")

        /** Multiples of the Amiga's own clock, as the other machines'. */
        val SPEEDS = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent_amiga", MachineSpeeds::multiple)

        /** The Amiga family: its games start on the model last used, where that one can start them. */
        val FAMILY = ModelFamily("amiga", "AMIGA", settingKey = "amiga_model")

        /** The A500s, and the floppy games made for them ("amiga": the id the family's first had). */
        val A500_GROUP = ModelGroup("amiga", "AMIGA 500", tag = "AMIGA", family = FAMILY)

        /**
         * The A1200s, and the WHDLoad games, which only they start (WHDLoad needs
         * Kickstart 2.0). They run the A500s' floppy games too, as the IIgs runs
         * the Apple II's: one may start on an A1200, a WHDLoad game never on an A500.
         */
        val A1200_GROUP = ModelGroup("amiga_1200", "AMIGA 1200", tag = "A1200", family = FAMILY, runs = setOf(A500_GROUP))

        /** The first model: the A500, the Amiga most games were made for. */
        val DEFAULT = A500

        /** The models PUAE builds as [core], one for each TV. */
        fun on(core: AmigaCoreModel): Set<AmigaModel> = entries.filterTo(mutableSetOf()) { it.core == core }

        /** SYS → MODEL's models. Profiles keep Pocket6502's one format name (SHARED_MODULES_DESIGN.md 6). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")
    }
}
