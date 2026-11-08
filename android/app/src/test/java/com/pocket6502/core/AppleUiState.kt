package com.pocket6502.core

/** The screen's state on [model], as the app starts it on an Apple. */
fun appleUiState(model: AppleModel = AppleModel.DEFAULT) = EmulatorUiState(
    model = model,
    lastModels = AppleModel.lastModels(kept = null, current = model.nativeId),
    videoMode = VideoMode.DEFAULT
)
