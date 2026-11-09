package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleModel

/** An [EngineStart] for tests: stock speed, half volumes, sound on, no ROM folder. */
fun engineStart(
    model: MachineModel = AppleModel.II,
    media: Map<SlotId, String> = emptyMap(),
    showBorder: Boolean = true,
    protectedSlots: List<MediaSlot> = emptyList(),
    familyStart: FamilyStart? = null
) = EngineStart(
    model = model,
    media = media,
    romDirectory = null,
    settings = StartSettings(
        videoMode = model.videoModes.firstOrNull(),
        speedPercent = 100,
        speakerVolumePercent = 50,
        soundCardVolumePercent = 50,
        audioMuted = false,
        showBorder = showBorder
    ),
    protectedSlots = protectedSlots,
    familyStart = familyStart
)
