package com.rainbowdev.pocket.core

/**
 * Mouse buttons held: button n is bit n (0: the left one, the IIgs's only
 * one; 1: the right one, the Amiga's second).
 */
@JvmInline
value class MouseButtons(val mask: Int) {
    val none: Boolean get() = mask == 0

    fun isHeld(button: Int): Boolean = mask and (1 shl button) != 0

    operator fun plus(other: MouseButtons) = MouseButtons(mask or other.mask)

    companion object {
        val NONE = MouseButtons(0)
        /** Button 0: the one a touchpad's tap presses. */
        val PRIMARY = MouseButtons(1)

        /** [PRIMARY] while [down], else [NONE]: a one-button control's state. */
        fun primary(down: Boolean) = if (down) PRIMARY else NONE

        /** Button [button] alone. */
        fun of(button: Int) = MouseButtons(1 shl button)
    }
}
