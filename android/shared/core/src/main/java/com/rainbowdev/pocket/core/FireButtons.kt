package com.rainbowdev.pocket.core

/**
 * The fire buttons a keyboard's profiles and controller maps can press
 * ([KeyboardLayout.fireButtons]), by index from 0: each one's label is
 * what the strips, the editor's palette and the controller editor call it.
 */
class FireButtons(val labels: List<String>) {
    init {
        require(labels.isNotEmpty()) { "a keyboard has at least one fire button" }
    }

    val indices: IntRange get() = labels.indices

    operator fun contains(index: Int): Boolean = index in indices

    /** What fire button [index] is called. */
    fun label(index: Int): String = labels.getOrNull(index) ?: error("no fire button $index among $labels")

    /** The choice of them in running text: "B0, B1, or B0+B1", "FIRE". */
    val choices: String
        get() = when (labels.size) {
            1 -> labels.single()
            2 -> labels.joinToString(" or ")
            else -> labels.dropLast(1).joinToString(", ") + ", or " + labels.last()
        }

    companion object {
        /** A joystick's one fire button. */
        val FIRE = FireButtons(listOf("FIRE"))
    }
}
