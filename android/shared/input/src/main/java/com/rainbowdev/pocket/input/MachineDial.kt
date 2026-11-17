package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.DialPort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The machine's one dial (the C64's paddles), shared by every DIAL and
 * PADDLE FIRE on the strips: where it's turned, and its fire. Each fire
 * button gets its own [FireButton], and the fire is down while any of them
 * holds it, so letting go of one doesn't drop the other's.
 *
 * Plain Kotlin, main thread. [send] gives the machine the turn and the fire
 * whenever either changes.
 */
class MachineDial(private val send: (turn: Float, firing: Boolean) -> Unit) {
    private val turned = MutableStateFlow(DialPort.MIDDLE)

    /** Where it's turned, 0 to 1: every DIAL shows it. */
    val turn: StateFlow<Float> = turned.asStateFlow()

    private val holding = mutableSetOf<FireButton>()

    private val firing: Boolean get() = holding.isNotEmpty()

    /** Turns it to [turn], 0 to 1. */
    fun turnTo(turn: Float) {
        require(turn in 0f..1f) { "the dial turns from 0 to 1, not to $turn" }
        if (turn == turned.value) return
        turned.value = turn
        send(turn, firing)
    }

    /** A new fire button on the dial. */
    fun fireButton(): FireButton = FireButton()

    inner class FireButton internal constructor() {
        /** This button is [down], or let go. */
        fun press(down: Boolean) {
            val before = firing
            if (down) holding += this else holding -= this
            if (firing != before) send(turned.value, firing)
        }
    }
}
