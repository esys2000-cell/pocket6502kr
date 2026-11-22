package com.rainbowdev.pocket.input

import android.content.Context
import com.rainbowdev.pocket.core.PocketConstants
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/** The phone's vibration motor ([TouchHaptics] in the app). */
interface Buzzer {
    val available: Boolean
    /** The motor can buzz softer or harder (not just on and off). */
    val strengthAdjustable: Boolean
    fun buzz(strengthPercent: Int, lengthMs: Int)
}

/** Touch-control vibration settings, shown in INPUT → HAPTICS. */
data class HapticsUi(
    val enabled: Boolean = false,
    val strengthPercent: Int = TouchHaptics.DEFAULT_STRENGTH_PERCENT,
    val lengthMs: Int = TouchHaptics.DEFAULT_LENGTH_MS,
    /** False on devices with no vibration motor: the menu says so. */
    val available: Boolean = true,
    /** False when the phone can only buzz at one strength: STRENGTH is greyed out. */
    val strengthAdjustable: Boolean = true
)

/** Where the haptics settings are kept (the app's settings; a fake in tests). */
interface HapticsStore {
    var enabled: Boolean
    var strengthPercent: Int
    var lengthMs: Int
}

/**
 * SYS → HAPTICS: a buzz on on-screen key presses, its strength and length,
 * kept and shown on the screen ([shown]).
 */
class HapticsSettings(
    private val shown: ScreenPart<HapticsUi>,
    private val store: HapticsStore,
    private val buzzer: Buzzer
) {
    fun setEnabled(enabled: Boolean) {
        shown.update { it.copy(enabled = enabled) }
        store.enabled = enabled
        if (enabled) test()
    }

    fun setStrength(percent: Int) {
        val value = percent.coerceIn(PocketConstants.PERCENT_RANGE)
        shown.update { it.copy(strengthPercent = value) }
        store.strengthPercent = value
    }

    fun setLength(ms: Int) {
        val value = ms.coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        shown.update { it.copy(lengthMs = value) }
        store.lengthMs = value
    }

    /** One buzz with the current settings, e.g. when a slider is let go. */
    fun test() {
        val h = shown.current
        buzzer.buzz(h.strengthPercent, h.lengthMs)
    }

    /** One on-screen key press outside the Apple keyboard (INPUT → WORDS), if haptics are on. */
    fun keyPressed() {
        val h = shown.current
        if (h.enabled) buzzer.buzz(h.strengthPercent, h.lengthMs)
    }

    /** A DIAL passed one of its ticks, or a drum one of its stops, if haptics are on: a light buzz, half the strength. */
    fun dialTick() {
        val h = shown.current
        if (h.enabled) buzzer.buzz((h.strengthPercent / 2).coerceAtLeast(1), h.lengthMs)
    }

    /** A DIAL reached an end, if haptics are on: a firm bump, full strength for twice as long. */
    fun dialStop() {
        val h = shown.current
        if (h.enabled) buzzer.buzz(h.strengthPercent, (h.lengthMs * 2).coerceAtMost(TouchHaptics.MAX_LENGTH_MS))
    }

    companion object {
        /** What SYS → HAPTICS shows at start: the kept settings, and what the motor can do. */
        fun shown(store: HapticsStore, buzzer: Buzzer) = HapticsUi(
            enabled = store.enabled,
            strengthPercent = store.strengthPercent,
            lengthMs = store.lengthMs,
            available = buzzer.available,
            strengthAdjustable = buzzer.strengthAdjustable
        )
    }
}

/**
 * [HapticsStore] in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Haptics on | input_system | haptics_enabled | off |
 * | Haptic strength | input_system | haptic_strength_percent | [TouchHaptics.DEFAULT_STRENGTH_PERCENT] |
 * | Haptic length | input_system | haptic_length_ms | [TouchHaptics.DEFAULT_LENGTH_MS] |
 */
class AppHapticsStore(context: Context) : HapticsStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    /** Off until the user turns it on, so updating doesn't suddenly start buzzing. */
    override var enabled: Boolean
        get() = input.getBoolean(ENABLED, false)
        set(value) = input.save { putBoolean(ENABLED, value) }

    override var strengthPercent: Int
        get() = input.getInt(STRENGTH, TouchHaptics.DEFAULT_STRENGTH_PERCENT).coerceIn(PocketConstants.PERCENT_RANGE)
        set(value) = input.save { putInt(STRENGTH, value) }

    override var lengthMs: Int
        get() = input.getInt(LENGTH, TouchHaptics.DEFAULT_LENGTH_MS).coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        set(value) = input.save { putInt(LENGTH, value) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val ENABLED = "haptics_enabled"
        const val STRENGTH = "haptic_strength_percent"
        const val LENGTH = "haptic_length_ms"
    }
}
