package com.pocket6502.input

import android.content.Context
import com.pocket6502.core.Buzzer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.roundToInt

/**
 * Plays the short buzz for touch controls. Settings (on/off, strength,
 * length) live in [com.pocket6502.core.HapticsSettings]; this only knows how to vibrate.
 */
class TouchHaptics(context: Context) : Buzzer {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    /** False on tablets and phones with no vibration motor. */
    override val available: Boolean = vibrator?.hasVibrator() == true

    /** False on phones that can only buzz at one strength (only LENGTH changes the feel). */
    override val strengthAdjustable: Boolean = available && vibrator?.hasAmplitudeControl() == true

    override fun buzz(strengthPercent: Int, lengthMs: Int) {
        val v = vibrator ?: return
        if (!available) return
        val amplitude = if (strengthAdjustable) amplitudeFor(strengthPercent)
        else VibrationEffect.DEFAULT_AMPLITUDE
        v.vibrate(VibrationEffect.createOneShot(lengthMs.coerceIn(MIN_LENGTH_MS, MAX_LENGTH_MS).toLong(), amplitude))
    }

    companion object {
        const val MIN_LENGTH_MS = 5
        const val MAX_LENGTH_MS = 50
        const val DEFAULT_LENGTH_MS = 20
        const val DEFAULT_STRENGTH_PERCENT = 60

        /** 0–100 % → Android's 1–255 (0 would mean no buzz at all). */
        fun amplitudeFor(strengthPercent: Int): Int =
            (strengthPercent.coerceIn(0, 100) * 255 / 100f).roundToInt().coerceIn(1, 255)
    }
}
