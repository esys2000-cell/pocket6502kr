package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily

enum class AppleModel(
    val nativeId: Int,
    val label: String,
    val keyboardFamily: AppleKeyboardFamily,
    /** SYS → SPEED's choices and the setting that keeps this machine's pick. */
    val speeds: MachineSpeeds = MachineSpeeds.APPLE_II,
    /** A Mockingboard in slot 4: SYS → AUDIO has its volume. */
    val hasMockingboard: Boolean = true,
    /** AppleWin's CRT colour modes ([VideoMode]): VIEW → VIDEO. The shaders work on every model. */
    val hasVideoModes: Boolean = true
) {
    II(0, "II", AppleKeyboardFamily.APPLE_II),
    II_PLUS(1, "II Plus", AppleKeyboardFamily.APPLE_II),
    IIE_ORIGINAL(2, "IIe Original", AppleKeyboardFamily.APPLE_IIE),
    IIE_ENHANCED(3, "IIe Enhanced", AppleKeyboardFamily.APPLE_IIE),
    /**
     * Runs on KEGS, not AppleWin ([EngineBridge]). Debug builds only for now
     * (IIGS_DESIGN.md). Its own keyboard family, so it has its own profiles,
     * and its own speeds (1 MHz, 2.8 MHz, 8 MHz). No Mockingboard, and the
     * picture is shown as KEGS draws it: the CRT modes are AppleWin's NTSC
     * colour, which super hi-res doesn't have (IIGS_DESIGN.md sections 4, 8).
     */
    IIGS(
        4, "IIgs", AppleKeyboardFamily.APPLE_IIGS, MachineSpeeds.APPLE_IIGS,
        hasMockingboard = false, hasVideoModes = false
    );

    companion object {
        fun fromNativeId(id: Int): AppleModel? = entries.find { it.nativeId == id }

        fun fromNativeIdOrDefault(id: Int): AppleModel =
            fromNativeId(id) ?: DEFAULT

        val DEFAULT = IIE_ENHANCED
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
