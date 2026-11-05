package com.pocket6502.core

import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.input.TouchHaptics

/** The phone's vibration motor ([TouchHaptics] in the app). */
interface Buzzer {
    val available: Boolean
    /** The motor can buzz softer or harder (not just on and off). */
    val strengthAdjustable: Boolean
    fun buzz(strengthPercent: Int, lengthMs: Int)
}

/** Where the haptics settings are kept (the app's settings; a fake in tests). */
interface HapticsStore {
    var enabled: Boolean
    var strengthPercent: Int
    var lengthMs: Int
}

/**
 * SYS → HAPTICS: a buzz on on-screen key presses, its strength and length,
 * kept and shown on the screen ([EmulatorUiState.haptics]).
 */
class HapticsSettings(
    private val ui: UiFeedback,
    private val store: HapticsStore,
    private val buzzer: Buzzer
) {
    fun setEnabled(enabled: Boolean) {
        ui.update { it.copy(haptics = it.haptics.copy(enabled = enabled)) }
        store.enabled = enabled
        if (enabled) test()
    }

    fun setStrength(percent: Int) {
        val value = percent.coerceIn(Pocket6502Constants.PERCENT_RANGE)
        ui.update { it.copy(haptics = it.haptics.copy(strengthPercent = value)) }
        store.strengthPercent = value
    }

    fun setLength(ms: Int) {
        val value = ms.coerceIn(TouchHaptics.MIN_LENGTH_MS, TouchHaptics.MAX_LENGTH_MS)
        ui.update { it.copy(haptics = it.haptics.copy(lengthMs = value)) }
        store.lengthMs = value
    }

    /** One buzz with the current settings, e.g. when a slider is let go. */
    fun test() {
        val h = ui.current.haptics
        buzzer.buzz(h.strengthPercent, h.lengthMs)
    }

    /** One on-screen key press outside the Apple keyboard (INPUT → WORDS), if haptics are on. */
    fun keyPressed() {
        val h = ui.current.haptics
        if (h.enabled) buzzer.buzz(h.strengthPercent, h.lengthMs)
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

/** [HapticsStore] in the app's settings. */
class AppHapticsStore(private val prefs: PreferencesManager) : HapticsStore {
    override var enabled by prefs::hapticsEnabled
    override var strengthPercent by prefs::hapticStrengthPercent
    override var lengthMs by prefs::hapticLengthMs
}
