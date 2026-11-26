package com.rainbowdev.pocket.commodore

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
import com.rainbowdev.pocket.core.PortOccupant
import com.rainbowdev.pocket.core.SoundCard
import com.rainbowdev.pocket.core.VideoModes

/**
 * The C64s vice-libretro's x64sc runs (SHARED_MODULES_DESIGN.md 9.11). The
 * SID is the model's, as on the real machines: the 6581 in the first two,
 * the 8580 in the C64C. Their stored ids start at 64, clear of the Apple's.
 */
enum class C64Model(
    override val storedId: Int,
    override val label: String,
    override val fullName: String,
    /** The model as VICE's `-model` names it. */
    val viceModel: String,
    /** An American machine: 60 fields a second, and a shorter frame. */
    val ntsc: Boolean
) : MachineModel {
    C64(64, "C64", "Commodore 64", "c64", ntsc = false),
    C64_NTSC(65, "C64 NTSC", "Commodore 64 NTSC", "ntsc", ntsc = true),
    C64C(66, "C64C", "Commodore 64C", "c64c", ntsc = false);

    override val terms: MachineTerms get() = TERMS
    override val speeds: MachineSpeeds get() = SPEEDS
    override val slots: List<MediaSlot> get() = C64Slots.ALL
    /** A cartridge starts itself; without one, drive 8 starts, else the tape ([C64Machine]). */
    override val bootOrder: List<MediaSlot> get() = BOOT_ORDER
    override val group: ModelGroup get() = GROUP
    override val keyboard: KeyboardLayout get() = C64Keyboard
    /** Its palettes ([C64Palette]): COLODORE until one is picked. */
    override val videoModes: VideoModes? get() = C64Palette.MODES
    override val hasBorder: Boolean get() = true
    /** Its tapes and disks ([C64Machine.fastLoading]). */
    override val loadsFast: Boolean get() = true
    override val soundCard: SoundCard? get() = null
    override val controlPorts: ControlPortHardware get() = PORTS
    override val mouse: MouseHardware get() = MouseHardware.InControlPort
    /** Drive 8's programs, by name ([C64Programs], [C64Start]). */
    override val startsPrograms: Boolean get() = true

    companion object {
        val TERMS = MachineTerms(machine = "C64", machineInFull = "Commodore 64")

        /** Multiples of the C64's own clock, as the Apple II's. */
        val SPEEDS = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent_c64", MachineSpeeds::multiple)

        /** One group: every C64 game runs on the model last used. */
        val FAMILY = ModelFamily("c64", "COMMODORE 64", settingKey = "c64_model")
        val GROUP = ModelGroup("c64", "COMMODORE 64", tag = "C64", family = FAMILY)

        /** As the C64's side reads; the joystick starts in CONTROL PORT 2, which most games read. */
        val PORTS = ControlPortHardware(
            id = "c64", title = "CONTROL PORTS", portNames = listOf("CONTROL PORT 1", "CONTROL PORT 2"), sticks = 1,
            devices = C64PortDevice.entries, startsWith = listOf(PortOccupant.Empty, PortOccupant.Joystick(0))
        )

        val DEFAULT = C64

        private val BOOT_ORDER = listOf(C64Slots.CARTRIDGE, C64Slots.PROGRAM, C64Slots.DRIVE_8, C64Slots.TAPE)

        /** SYS → MODEL's models. Profiles keep Pocket6502's one format name (SHARED_MODULES_DESIGN.md 6). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")
    }
}
