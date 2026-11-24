package com.rainbowdev.pocket.amiga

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
 * The Amigas Amiberry runs for Pocket6502 (SHARED_MODULES_DESIGN.md 17.2,
 * AM-a): the A500 (Kickstart 1.3, OCS) and the A1200 (Kickstart 3.1, AGA),
 * European (PAL) machines, as most Amiga games were made for. Their stored
 * ids start at 90, clear of the Apple's, the C64's and the Atari's.
 */
enum class AmigaModel(
    override val storedId: Int,
    override val label: String,
    override val fullName: String,
    /** The machine as the core's `amiberry_model` names it. */
    val coreModel: String
) : MachineModel {
    A500(90, "A500", "Amiga 500", "A500"),
    A1200(91, "A1200", "Amiga 1200", "A1200");

    override val terms: MachineTerms get() = TERMS
    override val speeds: MachineSpeeds get() = SPEEDS
    override val slots: List<MediaSlot> get() = AmigaSlots.ALL
    override val bootOrder: List<MediaSlot> get() = AmigaSlots.ALL
    override val group: ModelGroup get() = GROUP
    override val keyboard: KeyboardLayout get() = AmigaKeyboard
    override val videoModes: VideoModes? get() = null
    /** Amiberry draws the Amiga's overscan, the border round the picture; the crop is the core's. */
    override val hasBorder: Boolean get() = false
    /** Its floppies, loaded flat out with FAST LOADING ([AmigaMachine.loadingLights]). */
    override val loadsFast: Boolean get() = true
    override val soundCard: SoundCard? get() = null
    override val controlPorts: ControlPortHardware get() = AmigaPorts.PORTS
    /** The Amiga's mouse plugs into a control port, port 1 to start with. */
    override val mouse: MouseHardware get() = MouseHardware.InControlPort
    override val startsPrograms: Boolean get() = false
    /** It draws its text as graphics: WORDS can't read a word off its screen, so the picture's taps stay its mouse's. */
    override val textOnScreen: Boolean get() = false

    companion object {
        val TERMS = MachineTerms(machine = "Amiga", machineInFull = "Commodore Amiga")

        /**
         * Normal speed only: Amiberry keeps the Amiga's time itself
         * (FramePacing.CORE, AM-f); loads still run flat out with FAST
         * LOADING. MAX comes later, for every machine.
         */
        val SPEEDS = MachineSpeeds(listOf(MachineSpeeds.STOCK_PERCENT), "speed_percent_amiga", MachineSpeeds::multiple)

        /** One group: every Amiga game runs on the model last used. */
        val GROUP = ModelGroup("amiga", "AMIGA", settingKey = "amiga_model", tag = "AMIGA")

        /** The first model: the A500, the Amiga most games were made for. */
        val DEFAULT = A500

        /** SYS → MODEL's models. Profiles keep Pocket6502's one format name (SHARED_MODULES_DESIGN.md 6). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")
    }
}
