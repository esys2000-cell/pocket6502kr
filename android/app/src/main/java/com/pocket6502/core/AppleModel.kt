package com.pocket6502.core

import com.pocket6502.input.AppleKeyboardFamily

enum class AppleModel(
    val nativeId: Int,
    val label: String,
    val keyboardFamily: AppleKeyboardFamily
) {
    II(0, "II", AppleKeyboardFamily.APPLE_II),
    II_PLUS(1, "II Plus", AppleKeyboardFamily.APPLE_II),
    IIE_ORIGINAL(2, "IIe Original", AppleKeyboardFamily.APPLE_IIE),
    IIE_ENHANCED(3, "IIe Enhanced", AppleKeyboardFamily.APPLE_IIE),
    /**
     * Runs on KEGS, not AppleWin ([EngineBridge]). Debug builds only for now
     * (IIGS_DESIGN.md). Uses the IIe keyboard until the IIgs has its own.
     */
    IIGS(4, "IIgs", AppleKeyboardFamily.APPLE_IIE);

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
