package com.rainbowdev.pocket.core

/*
 * The Kit: a second family no app has, beside the Orb, for what changes
 * when an app has several families. One model, with its own words, its own
 * keyboard (the Orb Mark I's keys under another id), a cartridge port, a
 * colour mode, a ROM, and devices for its joystick ports.
 */

/** The Kit's words: named apart from the Orb's, so a test sees whose words are used. */
val KIT_TERMS = MachineTerms(machine = "Kit", machineInFull = "Kit One")

object KitSlots {
    /** A cartridge port: the Kit's only drive. */
    val CARTRIDGE = MediaSlot(
        SlotId(20), MediaKind.CARTRIDGE, "K", setOf("kit"), boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = 1024L * 1024, filePrefix = "_k", unnamedFile = "cart.kit"
    )

    val ALL = listOf(CARTRIDGE)
}

/** The Kit's keyboard: the Orb Mark I's keys, with profiles of its own (mouse controls for its port devices). */
object KitKeyboard : KeyboardLayout by OrbKeyboard.SMALL {
    override val id: String get() = "KIT"
    override val title: String get() = "Kit One"
    override val tabLabel: String get() = "KIT"
    override val gamepadProfileId: String get() = "kit-pad"
    override val mouseControls: MouseControls get() = MouseControls(KitPortDevice.TITLE)
}

/** The Kit's port devices (as the C64's 1351 and paddles). */
enum class KitPortDevice(
    override val index: Int,
    override val label: String,
    override val sticksOff: Boolean,
    override val controlNames: MouseControlNames
) : PortDeviceChoice {
    MOUSE(0, "KIT MOUSE", sticksOff = false, MouseControlNames.MOUSE),
    DIALS(1, "KIT DIALS", sticksOff = true, MouseControlNames(touchpad = "DIAL", button = "DIAL\nFIRE"));

    companion object {
        /** SYS's and the editor's name for them together. */
        const val TITLE = "KIT DEVICES"
    }
}

/** The Kit's one colour mode: its index is the Orb's none. */
enum class KitVideoMode(override val index: Int, override val label: String) : VideoModeChoice {
    LCD(10, "LCD")
}

/** The Kit's one ROM, a choice of one. */
object KitRom : RomChoice {
    override val group = "kit"
    override val label = "1"
    override val title = "Kit ROM 1"
}

enum class KitModel(override val storedId: Int, override val label: String) : MachineModel {
    ONE(100, "One");

    override val fullName: String get() = "Kit $label"
    override val terms: MachineTerms get() = KIT_TERMS
    override val speeds: MachineSpeeds get() = SPEEDS
    override val slots: List<MediaSlot> get() = KitSlots.ALL
    override val bootOrder: List<MediaSlot> get() = KitSlots.ALL
    override val group: ModelGroup get() = GROUP
    override val keyboard: KeyboardLayout get() = KitKeyboard
    override val videoModes: List<VideoModeChoice> get() = KitVideoMode.entries
    override val hasBorder: Boolean get() = false
    override val soundCard: SoundCard? get() = null
    override val startsPrograms: Boolean get() = false
    override val joystickPorts: JoystickPorts? get() = PORTS
    override val mouse: MouseHardware? get() = MOUSE

    companion object {
        val MOUSE = MouseHardware.InPort(KitPortDevice.TITLE, KitPortDevice.entries)
        /** Two digital ports, the second the stick's to begin with (as the C64's). */
        val PORTS = JoystickPorts(count = 2, default = 1)
        val GROUP = ModelGroup("kit", "KIT", settingKey = "kit_model", tag = "Kit")
        val SPEEDS = MachineSpeeds(listOf(MachineSpeeds.STOCK_PERCENT, 200), "speed_percent_kit") { "${it / 100}X" }
        val CATALOG = ModelCatalog(entries, ONE, profileFormat = "kit-custom-profile", defaultVideoMode = KitVideoMode.LCD)
    }
}
