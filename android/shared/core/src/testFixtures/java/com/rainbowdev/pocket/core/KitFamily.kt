package com.rainbowdev.pocket.core

/*
 * The Kit: a second family no app has, beside the Orb, for what changes
 * when an app has several families. One model, with its own words, its own
 * keyboard (the Orb Mark I's keys under another id), a cartridge port, a
 * colour mode, a ROM, and devices for its control ports.
 */

/** The Kit's words: named apart from the Orb's, so a test sees whose words are used. */
val KIT_TERMS = MachineTerms(machine = "Kit", machineInFull = "Kit One")

object KitSlots {
    /**
     * A cartridge port: the Kit's only drive. It takes the Orb's `.crt` too, as
     * machines of one maker share a format: a file two families' drives take.
     */
    val CARTRIDGE = MediaSlot(
        SlotId(20), MediaKind.CARTRIDGE, "K", setOf("kit", "crt"), boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = 1024L * 1024, filePrefix = "_k", unnamedFile = "cart.kit"
    )

    val ALL = listOf(CARTRIDGE)
}

/**
 * The Kit's keyboard: the Orb Mark I's keys, with profiles of its own
 * (controls for its port devices). As some real keyboards, it has no key for
 * a few characters ([MISSING]), so it types less than the Orb.
 */
object KitKeyboard : KeyboardLayout by OrbKeyboard.SMALL {
    /** The characters it has no key for. */
    const val MISSING = "~`{}|"

    override fun encode(action: String, modifiers: Modifiers): Int? =
        if (action.length == 1 && action[0] in MISSING) null else OrbKeyboard.SMALL.encode(action, modifiers)

    override val id: String get() = "KIT"
    override val title: String get() = "Kit One"
    override val tabLabel: String get() = "KIT"
    override val gamepadProfileId: String get() = "kit-pad"
    override val deviceControls = DeviceControls(
        KitPortDevice.TITLE,
        setOf(PortInput.Mouse, PortInput.Dial),
        mouseButtons = listOf(DeviceControlNames.LEFT_BUTTON, DeviceControlNames.RIGHT_BUTTON)
    )
}

/**
 * The Kit's port devices, as the C64's 1351 and paddles: the mouse, and
 * dials taking the dial; and a pen, a second device taking the mouse.
 */
enum class KitPortDevice(
    override val index: Int,
    override val storedName: String,
    override val label: String,
    override val shortLabel: String,
    override val input: PortInput
) : PortDeviceChoice {
    MOUSE(0, "kit-mouse", "KIT MOUSE", "MOUSE", PortInput.Mouse),
    DIALS(1, "kit-dials", "KIT DIALS", "DIALS", PortInput.Dial),
    PEN(2, "kit-pen", "KIT PEN", "PEN", PortInput.Mouse);

    companion object {
        /** SYS's and the editor's name for them together. */
        const val TITLE = "KIT DEVICES"
    }
}

/** The Kit's one colour mode: its index is also the Orb's SHARP's, as each family's modes are their own. */
enum class KitVideoMode(override val index: Int, override val label: String) : VideoModeChoice {
    LCD(0, "LCD");

    companion object {
        val MODES = VideoModes(entries, LCD, settingKey = "video_mode_kit")
    }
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
    override val videoModes: VideoModes? get() = KitVideoMode.MODES
    override val hasBorder: Boolean get() = false
    override val loadsFast: Boolean get() = false
    override val soundCard: SoundCard? get() = null
    override val startsPrograms: Boolean get() = false
    override val controlPorts: ControlPortHardware? get() = PORTS
    override val mouse: MouseHardware? get() = MouseHardware.InControlPort

    companion object {
        /** Two ports, the stick in the second to begin with (as the C64's). */
        val PORTS = ControlPortHardware(
            id = "kit", title = "KIT PORTS", portNames = listOf("KIT PORT 1", "KIT PORT 2"), sticks = 1,
            devices = KitPortDevice.entries, startsWith = listOf(PortOccupant.Empty, PortOccupant.Joystick(0))
        )
        val FAMILY = ModelFamily("kit", "KIT", settingKey = "kit_model")
        val GROUP = ModelGroup("kit", "KIT", tag = "Kit", family = FAMILY)
        val SPEEDS = MachineSpeeds(listOf(MachineSpeeds.STOCK_PERCENT, 200), "speed_percent_kit") { "${it / 100}X" }
        val CATALOG = ModelCatalog(entries, ONE, profileFormat = "kit-custom-profile")
    }
}
