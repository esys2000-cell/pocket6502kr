package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyboardLayout

enum class AppleModel(
    val nativeId: Int,
    override val label: String,
    val keyboardFamily: AppleKeyboardFamily,
    /** SYS → SPEED's choices and the setting that keeps this machine's pick. */
    override val speeds: MachineSpeeds = AppleSpeeds.II,
    /** How it has a Mockingboard in slot 4 (SYS → AUDIO). */
    val mockingboard: Mockingboard = Mockingboard.ALWAYS,
    /** AppleWin's CRT colour modes ([VideoMode]): VIEW → VIDEO. The shaders work on every model. */
    val hasVideoModes: Boolean = true,
    /** A border round the screen, in the colour the program sets: VIEW → BORDER shows or hides it. */
    val hasBorder: Boolean = false
) : MachineModel {
    II(0, "II", AppleKeyboardFamily.APPLE_II),
    II_PLUS(1, "II Plus", AppleKeyboardFamily.APPLE_II),
    IIE_ORIGINAL(2, "IIe Original", AppleKeyboardFamily.APPLE_IIE),
    IIE_ENHANCED(3, "IIe Enhanced", AppleKeyboardFamily.APPLE_IIE),
    /**
     * Runs on KEGS, not AppleWin ([AppleEngines]; IIGS_DESIGN.md). Its own
     * keyboard family, so it has its own profiles, and its own speeds
     * (1 MHz, 2.8 MHz, 8 MHz). The picture is shown as
     * KEGS draws it: the CRT modes are AppleWin's NTSC colour, which super
     * hi-res doesn't have (IIGS_DESIGN.md sections 4, 8). KEGS has a
     * Mockingboard, switched on in the Control Panel ([Mockingboard.CONTROL_PANEL]).
     * KEGS draws a border round the screen ([hasBorder]); VIEW → BORDER hides it.
     */
    IIGS(
        4, "IIgs", AppleKeyboardFamily.APPLE_IIGS, AppleSpeeds.IIGS,
        mockingboard = Mockingboard.CONTROL_PANEL, hasVideoModes = false, hasBorder = true
    );

    enum class Mockingboard {
        /** Always in slot 4 (AppleWin): SYS → AUDIO has its volume. */
        ALWAYS,
        /**
         * Slot 4 is the IIgs's built-in mouse port unless its Control Panel
         * sets it to Your Card, KEGS's Mockingboard. SYS → AUDIO switches it
         * (the IIgs restarts: the ROM reads slot 4 at power-on), and has its
         * volume while it's on.
         */
        CONTROL_PANEL
    }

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

        /** The keyboards of SYS > MODEL's models: the PROFILES tabs. */
        val KEYBOARDS = KeyboardCatalog(entries)

        /**
         * The II / IIe in use or last used: [kept] (the group's kept model), else
         * [current] if it's a II / IIe (before one was kept), else [DEFAULT].
         */
        fun appleII(kept: Int?, current: Int): AppleModel =
            kept?.let(::fromNativeId)?.takeIf { it.isAppleII }
                ?: fromNativeId(current)?.takeIf { it.isAppleII }
                ?: DEFAULT

        /**
         * The machine BOOT starts a library game on: the machine follows the
         * game (decided 2026-11-05). A IIgs game ([group]) starts the IIgs; any
         * other starts [appleII], the II/IIe in use or last used, even when the
         * IIgs is the current machine: the IIgs runs most Apple II games, but
         * too fast at its stock 2.8 MHz, and without save states.
         */
        fun forGame(group: ModelGroup?, appleII: AppleModel): AppleModel {
            require(appleII.isAppleII) { "$appleII isn't an Apple II model" }
            return if (group == IIGS_GROUP) IIGS else appleII
        }
    }
}

enum class VideoMode(val nativeIndex: Int, val label: String) {
    IDEAL(0, "IDEAL"),
    MON(1, "MON"),
    TV(2, "TV"),
    BW(3, "B&W"),
    AMBER(4, "AMBER"),
    GREEN(5, "GREEN"),
    WHITE(6, "WHITE");

    companion object {
        fun fromIndex(index: Int): VideoMode? = entries.find { it.nativeIndex == index }

        fun fromIndexOrDefault(index: Int): VideoMode =
            fromIndex(index) ?: DEFAULT

        val DEFAULT = TV
    }
}
