package com.rainbowdev.pocket.input

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How far a stick is pushed (-1..1 on each axis) turned into the joystick
 * position sent to the game, using a joystick's dead zone, sensitivity and
 * feel (response curve). Plain Kotlin so the touch joystick and a controller
 * stick share the same maths, and it can be unit tested.
 */
object JoystickResponse {
    /**
     * [rawX], [rawY]: how far the stick is pushed; anything beyond the edge
     * should already be clamped to the circle. Returns the position for the
     * game, each axis in -1..1.
     *
     * - Inside [deadZone] (0..1 of the radius) the stick is centred.
     * - Outside it, the distance is rescaled to 0..1, shaped by
     *   [responseCurve] (below 1 = snappy, above 1 = precise), multiplied by
     *   [sensitivity] and capped at 1. The direction never changes.
     */
    fun apply(
        rawX: Float,
        rawY: Float,
        deadZone: Float,
        sensitivity: Float,
        responseCurve: Float
    ): Pair<Float, Float> {
        val magnitude = sqrt(rawX * rawX + rawY * rawY)
        val scale = if (magnitude <= deadZone || deadZone >= 1f) {
            0f
        } else {
            val linear = (magnitude - deadZone) / (1f - deadZone)
            val curved = linear.toDouble().pow(responseCurve.toDouble()).toFloat()
            (curved * sensitivity).coerceIn(0f, 1f) / magnitude
        }
        return rawX * scale to rawY * scale
    }
}
