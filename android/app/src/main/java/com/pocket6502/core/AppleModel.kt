package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyboardLayout

enum class AppleModel(
    val nativeId: Int,
    override val label: String,
    val keyboardFamily: AppleKeyboardFamily,
    /** SYS → SPEED's choices and the setting that keeps this machine's pick. */
    override val speeds: MachineSpeeds = AppleSpeeds.II,
    /** The Mockingboard in slot 4 (SYS → AUDIO). */
    override val soundCard: SoundCard? = AppleSoundCards.MOCKINGBOARD,
    /** AppleWin's CRT colour modes ([VideoMode]). */
    override val videoModes: List<VideoModeChoice> = VideoMode.entries,
    override val hasBorder: Boolean = false,
    override val startsPrograms: Boolean = true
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
        soundCard = AppleSoundCards.IIGS_MOCKINGBOARD, videoModes = emptyList(), hasBorder = true,
        startsPrograms = false
    );

    override val storedId: Int get() = nativeId

    override val slots: List<MediaSlot> get() = AppleSlots.ALL

    override val keyboard: KeyboardLayout get() = keyboardFamily

    override val group: ModelGroup get() = if (this == IIGS) IIGS_GROUP else APPLE_II_GROUP

    /** One of the Apple II models AppleWin runs (II, II Plus, IIe), not the IIgs. */
    val isAppleII: Boolean get() = group == APPLE_II_GROUP

    companion object {
        /** The II, II Plus and IIe: Apple II games start on the one last used, even from the IIgs. */
        val APPLE_II_GROUP = ModelGroup("apple_ii", settingKey = "apple_ii_model")
        val IIGS_GROUP = ModelGroup("apple_iigs", settingKey = null, badge = "IIgs")

        fun fromNativeId(id: Int): AppleModel? = entries.find { it.nativeId == id }

        fun fromNativeIdOrDefault(id: Int): AppleModel =
            fromNativeId(id) ?: DEFAULT

        val DEFAULT = IIE_ENHANCED

        /** SYS → MODEL's models, and their keyboards (the PROFILES tabs). */
        val CATALOG = ModelCatalog(entries, DEFAULT)

        /**
         * The II / IIe in use or last used: [kept] (the group's kept model), else
         * [current] if it's a II / IIe (before one was kept), else [DEFAULT].
         */
        fun appleII(kept: Int?, current: Int?): AppleModel =
            kept?.let(::fromNativeId)?.takeIf { it.isAppleII }
                ?: current?.let(::fromNativeId)?.takeIf { it.isAppleII }
                ?: DEFAULT

        /**
         * Each group's model: the machine BOOT starts a library game on
         * follows the game (decided 2026-11-05). A IIgs game starts the IIgs;
         * any other the II / IIe in use or last used ([appleII]), even when
         * the IIgs is the current machine: the IIgs runs most Apple II games,
         * but too fast at its stock 2.8 MHz, and without save states.
         */
        fun lastModels(kept: Int?, current: Int?): LastModels = LastModels(
            gamesGroup = APPLE_II_GROUP,
            byGroup = mapOf(APPLE_II_GROUP to appleII(kept, current), IIGS_GROUP to IIGS)
        )
    }
}

/** The Apple's sound cards (kept out of [AppleModel]'s companion: its entries are built first). */
object AppleSoundCards {
    /** Always in slot 4 (AppleWin): SYS → AUDIO has its volume. */
    val MOCKINGBOARD = SoundCard("Mockingboard", switched = false)
    /**
     * Slot 4 is the IIgs's built-in mouse port unless its Control Panel sets
     * it to Your Card, KEGS's Mockingboard. SYS → AUDIO switches it (the
     * IIgs restarts: the ROM reads slot 4 at power-on), and has its volume
     * while it's on.
     */
    val IIGS_MOCKINGBOARD = SoundCard("Mockingboard", switched = true)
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
        fun fromIndex(index: Int): VideoMode? = entries.find { it.index == index }

        fun fromIndexOrDefault(index: Int): VideoMode =
            fromIndex(index) ?: DEFAULT

        val DEFAULT = TV
    }
}
