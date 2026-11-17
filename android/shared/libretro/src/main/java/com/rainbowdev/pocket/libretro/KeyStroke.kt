package com.rainbowdev.pocket.libretro

/**
 * [key] (a RETROK code), with [modifier] (a RETROK code, or 0) held a frame
 * either side of it: how a machine types one of its keyboard's bytes
 * ([TypingTable]), and what one of its keys sends ([code]). [NONE] is no key.
 */
data class KeyStroke(val key: Int, val modifier: Int = 0) {
    init {
        require(key == 0 || key in RETROK_CODES) { "$key isn't a RETROK code" }
        require(modifier == 0 || modifier in RETROK_CODES) { "modifier $modifier isn't a RETROK code" }
        require(key != 0 || modifier == 0) { "a modifier with no key" }
    }

    /**
     * The engine key code a libretro machine's keyboard gives for it
     * ([com.rainbowdev.pocket.core.KeyboardLayout.encode]), as the host takes
     * it (strokes.h).
     */
    val code: Int get() = key or (modifier shl MODIFIER_SHIFT)

    companion object {
        val NONE = KeyStroke(0)
        /** libretro's keys, RETROK_FIRST + 1 until RETROK_LAST (libretro.h). */
        val RETROK_CODES = 1 until 324
        private const val MODIFIER_SHIFT = 16
    }
}
