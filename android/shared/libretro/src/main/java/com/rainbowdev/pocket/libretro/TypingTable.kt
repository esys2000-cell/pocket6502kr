package com.rainbowdev.pocket.libretro

/**
 * The keys that type each of the keyboard's bytes: [strokes] has one for
 * every byte, a [KeyStroke.NONE] for those the machine can't type. Checked
 * when made, so a family's mistake shows in its own tests.
 */
class TypingTable(val strokes: List<KeyStroke>) {
    init {
        require(strokes.size == SIZE) { "a typing table has $SIZE strokes, not ${strokes.size}" }
    }

    /** The strokes as the host takes them (engine_jni.c): key, then modifier, for each byte. */
    internal fun hostPairs(): IntArray = strokes.flatMap { listOf(it.key, it.modifier) }.toIntArray()

    companion object {
        const val SIZE = 256

        /** A table from the bytes the machine can type; every other byte types nothing. */
        fun of(typed: Map<Int, KeyStroke>): TypingTable {
            require(typed.keys.all { it in 0 until SIZE }) { "bytes are 0 to ${SIZE - 1}" }
            return TypingTable(List(SIZE) { typed[it] ?: KeyStroke.NONE })
        }
    }
}
