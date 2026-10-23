package com.pocket6502.core

/** Where the machine settings are kept between runs (PreferencesManager; a map in tests). */
interface MachineSettingsStore {
    var speedPercent: Int
    var audioMuted: Boolean
    var speakerVolumePercent: Int
    var mockingboardVolumePercent: Int
    var videoModeIndex: Int
}

/**
 * Speed, sound and video mode: applied to the running machine (if any) and
 * kept for the next run. Each returns whether the change took. The machine
 * gets them again at every start (see MachineConfig), so a change made while
 * nothing runs is only stored.
 */
class MachineSettings(
    private val machine: MachineController,
    private val store: MachineSettingsStore
) {
    sealed interface Change {
        /** Applied (if running) and stored. */
        data object Saved : Change
        /** The machine refused it; nothing was stored. */
        data class Failed(val message: String) : Change
    }

    /** The [Pocket6502Constants.SPEED_PRESETS] the core can run: what the speed menu offers. */
    val speedPresets: List<Int> by lazy {
        Pocket6502Constants.SPEED_PRESETS.filter { it in machine.speedLimits }
    }

    /** Presets left out of [speedPresets]: a mistake in the list, worth a warning. */
    val rejectedSpeedPresets: List<Int>
        get() = Pocket6502Constants.SPEED_PRESETS - speedPresets.toSet()

    /** The fastest set speed (3.9x today): pasting runs at this. */
    val fastestSpeedPercent: Int get() = machine.speedLimits.last

    fun speed(percent: Int): Change =
        apply("Speed change failed", { nativeSetSpeedPercent(percent) }) { store.speedPercent = percent }

    fun speakerVolume(percent: Int): Change =
        apply("Speaker volume failed", { nativeSetSpeakerVolume(percent) }) { store.speakerVolumePercent = percent }

    fun mockingboardVolume(percent: Int): Change =
        apply("Mockingboard volume failed", { nativeSetMockingboardVolume(percent) }) {
            store.mockingboardVolumePercent = percent
        }

    /**
     * The video mode is stored even if the running machine refuses it: it's
     * what the user picked, and the next start applies it.
     */
    fun videoMode(index: Int): Change {
        store.videoModeIndex = index
        val result = machine.ifAlive { nativeSetVideoMode(index) }
        return if (result != null && result < 0) Change.Failed("Video mode failed (code $result)") else Change.Saved
    }

    fun audioMuted(muted: Boolean) {
        store.audioMuted = muted
        machine.ifAlive { nativeSetAudioMuted(muted) }
    }

    private inline fun apply(failure: String, noinline call: EmulatorBridgeApi.() -> Int, save: () -> Unit): Change {
        val result = machine.ifAlive(call)
        if (result != null && result < 0) return Change.Failed("$failure (code $result)")
        save()
        return Change.Saved
    }
}
