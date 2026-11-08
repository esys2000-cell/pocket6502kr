package com.pocket6502.core

/** The screen's state on [model], as the app starts it on an Apple. */
fun appleUiState(model: AppleModel = AppleModel.DEFAULT) = EmulatorUiState(
    model = model,
    lastModels = LastModels.of(AppleModel.CATALOG, { null }, model.nativeId),
    videoMode = VideoMode.DEFAULT
)
