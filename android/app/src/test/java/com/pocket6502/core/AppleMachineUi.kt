package com.pocket6502.core

import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineUi

/** The machine as the screen shows it on [model], as the app starts it on an Apple. */
fun appleMachineUi(model: AppleModel = AppleModel.DEFAULT) = MachineUi(
    model = model,
    lastModels = LastModels.of(AppleModel.CATALOG, { null }, model.nativeId),
    videoMode = VideoMode.DEFAULT
)
