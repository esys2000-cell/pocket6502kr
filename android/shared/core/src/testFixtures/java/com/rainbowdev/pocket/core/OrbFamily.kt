package com.rainbowdev.pocket.core

/*
 * The Orb: a machine family no app has, for the shared modules' tests
 * ([FAKE_TERMS] and [GRAND_TERMS] are its words). It has what a real
 * family has, so the shared code is tested on every case without one
 * family's data: two groups of models, three keyboards (one with capitals
 * only, one with a mouse), two floppies, a hard disk, a tape deck and a
 * cartridge port, two speed tables, a sound card that's switched and one
 * that isn't.
 */

/**
 * The Orb's drives: two floppies, the first booting; a hard disk and a
 * cartridge port that take media only at start; a tape deck.
 */
object OrbSlots {
    private const val MAX_BYTES = 40L * 1024 * 1024

    val HARD_DISKS = setOf("hdv")
    val FLOPPIES = setOf("dsk", "do", "po", "2mg", "2img", "nib", "woz")

    val D1 = MediaSlot(
        SlotId(1), MediaKind.FLOPPY, "D1", FLOPPIES, boots = true,
        hasLight = true, takesWriteProtect = true, maxBytes = MAX_BYTES, filePrefix = "_d1", unnamedFile = "disk1.dsk"
    )
    val D2 = MediaSlot(
        SlotId(2), MediaKind.FLOPPY, "D2", FLOPPIES, boots = false,
        hasLight = true, takesWriteProtect = true, maxBytes = MAX_BYTES, filePrefix = "_d2", unnamedFile = "disk2.dsk"
    )
    val HD = MediaSlot(
        SlotId(7), MediaKind.HARD_DISK, "HD", HARD_DISKS,
        boots = true, onlyAtStart = true, hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES,
        filePrefix = "_hd", unnamedFile = "disk.hdv"
    )

    /** A tape deck: a tape game boots from it. */
    val TAPE = MediaSlot(
        SlotId(8), MediaKind.TAPE, "T", setOf("tap"), boots = true,
        hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_t", unnamedFile = "tape.tap"
    )
    /** A cartridge port: a cartridge goes in with the machine off. */
    val CARTRIDGE = MediaSlot(
        SlotId(10), MediaKind.CARTRIDGE, "C", setOf("crt"), boots = true, onlyAtStart = true,
        hasLight = false, takesWriteProtect = false, maxBytes = MAX_BYTES, filePrefix = "_c", unnamedFile = "cart.crt"
    )

    val ALL = listOf(D1, D2, HD, TAPE, CARTRIDGE)

    /** The cartridge starts first, then the hard disk, before the floppies and the tape. */
    val BOOT_ORDER = listOf(CARTRIDGE, HD, D1, TAPE)
}

/** The Orb's drives' IDs, by the names the tests use. */
val D1 = OrbSlots.D1.id
val D2 = OrbSlots.D2.id
val HD = OrbSlots.HD.id

/** The Orb's speeds: multiples on the Marks, MHz on the Grand. */
object OrbSpeeds {
    val MARK = MachineSpeeds(listOf(50, 100, 200, 300), "speed_percent", MachineSpeeds::multiple)
    val GRAND = MachineSpeeds(listOf(37, MachineSpeeds.STOCK_PERCENT, 286), "speed_percent_grand") { "${it * 28 / 1000f} MHz" }
}

/** The Orb's colour modes. */
enum class OrbVideoMode(override val index: Int, override val label: String) : VideoModeChoice {
    SHARP(0, "SHARP"),
    TV(2, "TV"),
    AMBER(4, "AMBER");

    companion object {
        /** The Marks' modes, kept under the key the Apple's would be. */
        val MODES = VideoModes(entries, SHARP, settingKey = "video_mode")
    }
}

/** The Orb's own start: a program to run once it's on. */
data class OrbStart(override val title: String) : FamilyStart

/** The Grand's two ROMs, newest first, and each one's [file]: either starts it, and a game can need one. */
enum class OrbRom(override val label: String, val file: String) : RomChoice {
    ROM_B("B", "Grand_B.rom"),
    ROM_A("A", "Grand_A.rom");

    override val group: String get() = "grand"
    override val title: String get() = "Grand ROM $label"
}

object OrbSoundCards {
    /** Always in. */
    val CHIME = SoundCard("Chime", "CH")
    /** In only when switched on. */
    val GRAND_CHIME = SoundCard("Chime", "CH", SoundCard.Switch("The Grand restarts with its Chime in."))
}

enum class OrbModel(
    override val storedId: Int,
    override val label: String,
    val keyboardLayout: OrbKeyboard,
    override val speeds: MachineSpeeds = OrbSpeeds.MARK,
    override val soundCard: SoundCard? = OrbSoundCards.CHIME,
    override val videoModes: VideoModes? = OrbVideoMode.MODES,
    override val hasBorder: Boolean = false,
    override val loadsFast: Boolean = false,
    override val startsPrograms: Boolean = true,
    override val mouse: MouseHardware? = null
) : MachineModel {
    MARK_I(0, "Mark I", OrbKeyboard.SMALL, startsPrograms = false),
    MARK_II(1, "Mark II", OrbKeyboard.SMALL),
    MARK_III(2, "Mark III", OrbKeyboard.FULL),
    MARK_III_PLUS(3, "Mark III Plus", OrbKeyboard.FULL),
    GRAND(
        4, "Grand", OrbKeyboard.GRAND, OrbSpeeds.GRAND, OrbSoundCards.GRAND_CHIME,
        videoModes = null, hasBorder = true, startsPrograms = false, mouse = MouseHardware.BuiltIn
    );

    override val fullName: String get() = "Orb $label"
    override val terms: MachineTerms get() = if (this == GRAND) GRAND_TERMS else FAKE_TERMS
    override val slots: List<MediaSlot> get() = OrbSlots.ALL
    override val bootOrder: List<MediaSlot> get() = OrbSlots.BOOT_ORDER
    override val keyboard: KeyboardLayout get() = keyboardLayout
    override val group: ModelGroup get() = if (this == GRAND) GRAND_GROUP else MARK_GROUP
    override val controlPorts: ControlPortHardware? get() = if (this == GRAND) GRAND_PORTS else null

    companion object {
        /** The Marks and the Grand: one line, two engines, as the Apple II's II-to-IIe and IIgs are. */
        val FAMILY = ModelFamily("orb", "ORB", settingKey = "orb_model")
        val MARK_GROUP = ModelGroup("orb_mark", "ORB MARK", tag = "Mark", family = FAMILY)
        val GRAND_GROUP = ModelGroup("orb_grand", "ORB GRAND", tag = "Grand", family = FAMILY, runs = setOf(MARK_GROUP))
        val DEFAULT = MARK_III_PLUS
        /** The Grand's two ports, for the stick alone: in the second to begin with. */
        val GRAND_PORTS = ControlPortHardware(
            id = "orb_grand", title = "PORTS", portNames = listOf("PORT 1", "PORT 2"), sticks = 1,
            devices = emptyList(), startsWith = listOf(PortOccupant.Empty, PortOccupant.Joystick(0))
        )
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "orb-custom-profile")
    }
}

/** The machine as the screen shows it on [model], as an app starts it on an Orb. */
fun orbMachineUi(model: OrbModel = OrbModel.DEFAULT) = MachineUi(
    model = model,
    lastModels = LastModels.of(OrbModel.CATALOG, { null }, model.storedId),
    videoMode = model.videoModes?.default
)

/**
 * This machine switched to [model] as a test needs it: with its modes'
 * default on VIEW → VIDEO (the app's switch, `MachineSettingsUi.useModel`,
 * shows the one they keep).
 */
fun MachineUi.switchedTo(model: MachineModel): MachineUi = copy(model = model, videoMode = model.videoModes?.default)
