package com.pocket6502.core

import com.pocket6502.input.KeyboardLayout

/** The machine as the screen shows it: which one, whether it runs, and SYS's settings for it. */
data class MachineUi(
    val emuRunning: Boolean = false,
    val nativeReady: Boolean = false,
    /** The current model's speed: percent of its stock speed ([MachineSpeeds]). */
    val speedPercent: Int = MachineSpeeds.STOCK_PERCENT,
    /** The current model's speed menu choices its engine can run (see MachineSettings.speedPresets). */
    val speedPresets: List<Int> = emptyList(),
    val audioMuted: Boolean = false,
    val speakerVolumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    /** The model's sound card ([MachineModel.soundCard]): its volume, and whether a switched one is in. */
    val soundCard: SoundCardUi = SoundCardUi(),
    val model: MachineModel,
    /** Each group's model in use or last used: a game starts on its group's. */
    val lastModels: LastModels,
    /** VIEW → VIDEO's pick, kept for the models that have modes ([MachineModel.videoModes]). */
    val videoMode: VideoModeChoice,
    /** VIEW → BORDER, on a model with one ([MachineModel.hasBorder]). */
    val showBorder: Boolean = true
) {
    val keyboard: KeyboardLayout
        get() = model.keyboard

    /** The model's sound card if it's in now: always, or a switched one when switched on. */
    val soundCardIn: SoundCard?
        get() = model.soundCard?.takeIf { !it.switched || soundCard.on == true }
}

/**
 * SYS → AUDIO's sound card: [volumePercent] (one setting for every model's
 * card), and whether a switched card is in: null when not known (no model
 * with it has run since the app started).
 */
data class SoundCardUi(
    val volumePercent: Int = Pocket6502Constants.DEFAULT_VOLUME_PERCENT,
    val on: Boolean? = null
)
