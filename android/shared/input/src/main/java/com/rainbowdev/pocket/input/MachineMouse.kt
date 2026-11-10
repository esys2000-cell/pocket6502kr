package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.MouseButtons

/**
 * The machine's one mouse, shared by everything that moves it: the picture's
 * touchpad, touchpads and mouse buttons on the strips, a captured real mouse.
 * Each gets its own [Hand]. A button is down while any hand holds it, so
 * letting go of a strip's mouse button doesn't drop a drag a touchpad still
 * holds, and a touchpad's tap doesn't let go of a button held on the strip.
 *
 * Plain Kotlin, main thread. [send] moves the pointer by [dx], [dy] (frame
 * pixels) with the buttons [held]; [sync] starts the pointer from where the
 * machine shows it (see PictureTouchpad's sync).
 */
class MachineMouse(
    private val send: (dx: Int, dy: Int, held: MouseButtons) -> Unit,
    private val sync: () -> Unit
) {
    private val holding = mutableMapOf<Hand, MouseButtons>()

    private val held: MouseButtons get() = holding.values.fold(MouseButtons.NONE, MouseButtons::plus)

    /** A new hand on the mouse, for one thing that moves it. */
    fun hand(): Hand = Hand()

    inner class Hand internal constructor() {
        /** Moves the pointer by [dx], [dy] with this hand holding [buttons]. */
        fun move(dx: Int, dy: Int, buttons: MouseButtons) {
            val before = held
            if (buttons.none) holding -= this else holding[this] = buttons
            val now = held
            if (dx != 0 || dy != 0 || now != before) send(dx, dy, now)
        }

        /** Starts the pointer from where the machine shows it; skipped while any hand holds a button. */
        fun sync() {
            if (held.none) this@MachineMouse.sync()
        }
    }
}
