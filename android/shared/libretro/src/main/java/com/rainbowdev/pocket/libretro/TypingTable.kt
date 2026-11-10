package com.rainbowdev.pocket.libretro

/**
 * The keys that type each of the keyboard's bytes: [strokes] has one for
 * every byte, a [TypingStroke.NONE] for those the machine can't type. Checked
 * when made, so a family's mistake shows in its own tests.
 */
class TypingTable(val strokes: List<TypingStroke>) {
    init {
        require(strokes.size == SIZE) { "a typing table has $SIZE strokes, not ${strokes.size}" }
        strokes.forEachIndexed { byte, stroke ->
            require(stroke.key == 0 || stroke.key in RETROK_CODES) { "byte $byte: ${stroke.key} isn't a RETROK code" }
            require(stroke.modifier == 0 || stroke.modifier in RETROK_CODES) {
                "byte $byte: modifier ${stroke.modifier} isn't a RETROK code"
            }
            require(stroke.key != 0 || stroke.modifier == 0) { "byte $byte: a modifier with no key" }
        }
    }

    /** The strokes as the host takes them (engine_jni.c): key, then modifier, for each byte. */
    internal fun hostPairs(): IntArray = strokes.flatMap { listOf(it.key, it.modifier) }.toIntArray()

    companion object {
        const val SIZE = 256
        /** libretro's keys, RETROK_FIRST + 1 until RETROK_LAST (libretro.h). */
        val RETROK_CODES = 1 until 324

        /** A table from the bytes the machine can type; every other byte types nothing. */
        fun of(typed: Map<Int, TypingStroke>): TypingTable {
            require(typed.keys.all { it in 0 until SIZE }) { "bytes are 0 to ${SIZE - 1}" }
            return TypingTable(List(SIZE) { typed[it] ?: TypingStroke.NONE })
        }
    }
}

/** [key] (a RETROK code), with [modifier] (a RETROK code, or 0) held a frame either side of it. */
data class TypingStroke(val key: Int, val modifier: Int = 0) {
    companion object {
        val NONE = TypingStroke(0)
    }
}
