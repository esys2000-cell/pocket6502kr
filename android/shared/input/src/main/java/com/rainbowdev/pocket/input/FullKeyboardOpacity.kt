package com.rainbowdev.pocket.input

/**
 * How see-through the Full keyboard's keys are, in percent: 30–100 in 5 %
 * steps, set with the ◑ slider. Below 30 % the keys are hard to see but still
 * type; HIDE is for a clear screen.
 */
object FullKeyboardOpacity {
    const val MIN = 30
    const val MAX = 100
    const val STEP = 5

    /** The old default was the third of 50 / 70 / 90 %. */
    const val DEFAULT = 90

    /** Slider stops between [MIN] and [MAX], for Material's `steps`. */
    const val SLIDER_STEPS = (MAX - MIN) / STEP - 1

    /** [percent] on a [STEP] and within [MIN]..[MAX]. */
    fun coerce(percent: Int): Int {
        val stepped = MIN + Math.round((percent - MIN) / STEP.toFloat()) * STEP
        return stepped.coerceIn(MIN, MAX)
    }
}
