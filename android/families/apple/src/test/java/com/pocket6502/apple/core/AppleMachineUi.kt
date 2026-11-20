package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineUi

/** The machine as the screen shows it on [model], as the app starts it on an Apple. */
fun appleMachineUi(model: AppleModel = AppleModel.DEFAULT) = MachineUi(
    model = model,
    lastModels = LastModels.of(AppleModel.CATALOG, { null }, model.nativeId),
    videoMode = model.videoModes?.default
)

/** Apple's drives' IDs, by the names the tests use. */
val D1 = AppleSlots.D1.id
val D2 = AppleSlots.D2.id
val HD = AppleSlots.HD.id
