package com.rainbowdev.pocket.core


/** An [EngineStart] for tests: stock speed, half volumes, sound on, no ROM folder unless given. */
fun engineStart(
    model: MachineModel = OrbModel.MARK_I,
    media: Map<SlotId, String> = emptyMap(),
    showBorder: Boolean = true,
    protectedSlots: List<MediaSlot> = emptyList(),
    familyStart: FamilyStart? = null,
    romDirectory: String? = null,
    plugged: PluggedIn? = null
) = EngineStart(
    model = model,
    media = media,
    romDirectory = romDirectory,
    settings = StartSettings(
        videoMode = model.videoModes.firstOrNull(),
        speedPercent = 100,
        speakerVolumePercent = 50,
        soundCardVolumePercent = 50,
        audioMuted = false,
        showBorder = showBorder,
        plugged = plugged
    ),
    protectedSlots = protectedSlots,
    familyStart = familyStart
)
