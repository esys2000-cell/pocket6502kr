package com.pocket6502.input

/**
 * The machine's one mouse, shared by everything that moves it: the picture's
 * touchpad, touchpads and mouse buttons on the strips, a captured real mouse.
 * Each gets its own [Hand]. The button is down while any hand holds it, so
 * letting go of a strip's mouse button doesn't drop a drag a touchpad still
 * holds, and a touchpad's tap doesn't let go of a button held on the strip.
 *
 * Plain Kotlin, main thread. [send] moves the pointer by [dx], [dy] (frame
 * pixels) with the button [down]; [sync] starts the pointer from where the
 * machine shows it (see IigsTouchpad's sync).
 */
class MachineMouse(
    private val send: (dx: Int, dy: Int, down: Boolean) -> Unit,
    private val sync: () -> Unit
) {
    private val holding = mutableSetOf<Hand>()

    private val down: Boolean get() = holding.isNotEmpty()

    /** A new hand on the mouse, for one thing that moves it. */
    fun hand(): Hand = Hand()

    inner class Hand internal constructor() {
        /** Moves the pointer by [dx], [dy] with this hand holding the button or not ([down]). */
        fun move(dx: Int, dy: Int, down: Boolean) {
            val wasDown = this@MachineMouse.down
            if (down) holding += this else holding -= this
            if (dx != 0 || dy != 0 || this@MachineMouse.down != wasDown) send(dx, dy, this@MachineMouse.down)
        }

        /** Starts the pointer from where the machine shows it; skipped while any hand holds the button. */
        fun sync() {
            if (!down) this@MachineMouse.sync()
        }
    }
}
