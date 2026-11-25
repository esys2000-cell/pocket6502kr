package com.pocket6502.apple.core

import com.pocket6502.apple.input.AppleKeyboardFamily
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
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.core.SoundCard
import com.rainbowdev.pocket.core.VideoModeChoice
import com.rainbowdev.pocket.core.VideoModes

enum class AppleModel(
    val nativeId: Int,
    override val label: String,
    val keyboardFamily: AppleKeyboardFamily,
    /** SYS → SPEED's choices and the setting that keeps this machine's pick. */
    override val speeds: MachineSpeeds = AppleSpeeds.II,
    /** The Mockingboard in slot 4 (SYS → AUDIO). */
    override val soundCard: SoundCard? = AppleSoundCards.MOCKINGBOARD,
    /** AppleWin's CRT colour modes ([VideoMode]). */
    override val videoModes: VideoModes? = VideoMode.MODES,
    override val hasBorder: Boolean = false,
    override val loadsFast: Boolean = false,
    override val startsPrograms: Boolean = true,
    override val mouse: MouseHardware? = null
) : MachineModel {
    /** Its ROM waits at the Monitor: no START A PROGRAM. */
    II(0, "II", AppleKeyboardFamily.APPLE_II, startsPrograms = false),
    II_PLUS(1, "II Plus", AppleKeyboardFamily.APPLE_II),
    IIE_ORIGINAL(2, "IIe Original", AppleKeyboardFamily.APPLE_IIE),
    IIE_ENHANCED(3, "IIe Enhanced", AppleKeyboardFamily.APPLE_IIE),
    /**
     * Runs on KEGS, not AppleWin ([AppleEngines]; IIGS_DESIGN.md). Its own
     * keyboard family, so it has its own profiles, and its own speeds
     * (1 MHz, 2.8 MHz, 8 MHz). The picture is shown as
     * KEGS draws it: the CRT modes are AppleWin's NTSC colour, which super
     * hi-res doesn't have (IIGS_DESIGN.md sections 4, 8). KEGS has a
     * Mockingboard, switched on in the Control Panel ([AppleSoundCards.IIGS_MOCKINGBOARD]).
     * KEGS draws a border round the screen ([hasBorder]); VIEW → BORDER hides it.
     */
    IIGS(
        4, "IIgs", AppleKeyboardFamily.APPLE_IIGS, AppleSpeeds.IIGS,
        soundCard = AppleSoundCards.IIGS_MOCKINGBOARD, videoModes = null, hasBorder = true,
        startsPrograms = false, mouse = MouseHardware.BuiltIn
    );

    override val storedId: Int get() = nativeId

    override val fullName: String get() = "Apple $label"

    override val terms: MachineTerms get() = TERMS

    override val slots: List<MediaSlot> get() = AppleSlots.ALL

    /** The hard disk's card, in slot 7, starts before the floppies' in slot 6. */
    override val bootOrder: List<MediaSlot> get() = BOOT_ORDER

    override val keyboard: KeyboardLayout get() = keyboardFamily

    /** One game port, analogue. */
    override val controlPorts: ControlPortHardware? get() = null

    /** Its game port's paddles: the stick is paddles 0 and 1, and the DIAL turns paddle 0. */
    override val gamePortInputs: Set<PortInput> get() = GAME_PORT_INPUTS

    override val group: ModelGroup get() = if (this == IIGS) IIGS_GROUP else APPLE_II_GROUP

    /** One of the Apple II models AppleWin runs (II, II Plus, IIe), not the IIgs. */
    val isAppleII: Boolean get() = group == APPLE_II_GROUP

    companion object {
        /** What every Apple's game port takes beside the stick ([gamePortInputs]). */
        private val GAME_PORT_INPUTS = setOf(PortInput.Dial)

        /**
         * The II, II Plus and IIe: Apple II games start on the one last used,
         * even from the IIgs (decided 2026-11-05): the IIgs runs most Apple II
         * games, but too fast at its stock 2.8 MHz, and without save states.
         */
        /** The II to the IIe Enhanced and the IIgs: one line, so SYS → MODEL remembers one of them. */
        val FAMILY = ModelFamily("apple_ii", "APPLE II", settingKey = "apple_ii_family_model")
        val APPLE_II_GROUP = ModelGroup("apple_ii", "APPLE II", tag = "APPLE II", family = FAMILY)
        val IIGS_GROUP = ModelGroup("apple_iigs", "APPLE IIgs", tag = "IIgs", family = FAMILY, runs = setOf(APPLE_II_GROUP))

        fun fromNativeId(id: Int): AppleModel? = entries.find { it.nativeId == id }

        val DEFAULT = IIE_ENHANCED

        private val BOOT_ORDER = listOf(AppleSlots.HD, AppleSlots.D1)

        /** Every model's: the shared texts say "the Apple" and "Apple II" on the IIgs too. */
        val TERMS = MachineTerms(machine = "Apple", machineInFull = "Apple II")

        /** SYS → MODEL's models, and their keyboards (the PROFILES tabs). */
        val CATALOG = ModelCatalog(entries, DEFAULT, profileFormat = "pocket6502-custom-profile")
    }
}

/** The Apple's sound cards (kept out of [AppleModel]'s companion: its entries are built first). */
object AppleSoundCards {
    /** Always in slot 4 (AppleWin): SYS → AUDIO has its volume. */
    val MOCKINGBOARD = SoundCard("Mockingboard", "MB")
    /**
     * Slot 4 is the IIgs's built-in mouse port unless its Control Panel sets
     * it to Your Card, KEGS's Mockingboard. SYS → AUDIO switches it (the
     * IIgs restarts: the ROM reads slot 4 at power-on), and has its volume
     * while it's on.
     *
     * On a IIgs every interrupt goes through the ROM first, and some Apple II
     * games' Mockingboard music doesn't expect it
     * (KEGS/doc/README.a2.compatibility.txt). On a real IIgs too, so
     * switching it on warns rather than anything being fixed.
     */
    val IIGS_MOCKINGBOARD = SoundCard(
        "Mockingboard", "MB",
        SoundCard.Switch(
            "The IIgs restarts with a Mockingboard in slot 4, in place of its mouse port. " +
                "IIgs programs can still use the mouse, but Apple II programs that need one " +
                "through slot 4 won't find it.\n\n" +
                "Some Apple II games don't work with a Mockingboard on a IIgs, for example " +
                "Ultima IV and V. Real IIgs machines have the same problem. If a game crashes " +
                "or hangs, switch the Mockingboard off, or play the game on the IIe instead."
        )
    )
}

enum class VideoMode(override val index: Int, override val label: String) : VideoModeChoice {
    IDEAL(0, "IDEAL"),
    MON(1, "MON"),
    TV(2, "TV"),
    BW(3, "B&W"),
    AMBER(4, "AMBER"),
    GREEN(5, "GREEN"),
    WHITE(6, "WHITE");

    companion object {
        val DEFAULT = TV

        /** VIEW → VIDEO on the II, II Plus and IIe, kept under the Apple's old `video_mode`. */
        val MODES = VideoModes(entries, DEFAULT, settingKey = "video_mode")
    }
}
