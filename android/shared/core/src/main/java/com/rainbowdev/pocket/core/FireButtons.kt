package com.rainbowdev.pocket.core

/**
 * One fire button a profile or controller map can press: its [label], what
 * the strips, the editor's palette and the controller editor call it, and the
 * machine's buttons it holds down ([held], bit n = the machine's button n,
 * as the engine's fire buttons take them).
 */
data class FireButton(val label: String, val held: Int) {
    init {
        require(held != 0) { "fire button $label holds no button" }
    }
}

/** The fire buttons a keyboard's profiles and controller maps can press ([KeyboardLayout.fireButtons]), by index from 0. */
data class FireButtons(val buttons: List<FireButton>) {
    init {
        require(buttons.isNotEmpty()) { "a keyboard has at least one fire button" }
    }

    val indices: IntRange get() = buttons.indices

    val labels: List<String> get() = buttons.map { it.label }

    operator fun contains(index: Int): Boolean = index in indices

    /** Fire button [index]. */
    operator fun get(index: Int): FireButton = getOrNull(index) ?: error("no fire button $index among $labels")

    fun getOrNull(index: Int): FireButton? = buttons.getOrNull(index)

    /** What fire button [index] is called. */
    fun label(index: Int): String = get(index).label

    /** The choice of them in running text: "B0, B1, or B0+B1", "FIRE". */
    val choices: String
        get() = when (buttons.size) {
            1 -> labels.single()
            2 -> labels.joinToString(" or ")
            else -> labels.dropLast(1).joinToString(", ") + ", or " + labels.last()
        }

    companion object {
        /** A joystick's one fire button. */
        val FIRE = FireButtons(listOf(FireButton("FIRE", held = 0b1)))
    }
}
