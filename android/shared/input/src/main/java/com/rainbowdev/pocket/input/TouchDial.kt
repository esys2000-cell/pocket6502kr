package com.rainbowdev.pocket.input

/**
 * The machine's dial as the strips' DIALs and PADDLE FIREs use it, with what
 * a hand feels (each follows haptics): [press] a fire button pressed, [tick]
 * a DIAL passing one of its ticks, [stop] a DIAL reaching an end.
 */
data class TouchDial(
    val dial: MachineDial,
    val press: () -> Unit,
    val tick: () -> Unit,
    val stop: () -> Unit
)
