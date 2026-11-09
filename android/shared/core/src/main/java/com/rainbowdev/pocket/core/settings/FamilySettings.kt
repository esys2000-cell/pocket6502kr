package com.rainbowdev.pocket.core.settings

import com.rainbowdev.pocket.core.VideoModeChoice

/**
 * Where a family's answers to the settings every family has are stored, and
 * their defaults ([AppMachineSettingsStore]). A setting only the family has, it
 * keeps itself. A stored name never changes: that would lose the setting.
 */
class FamilySettings(
    /** The machine last chosen (input_system). */
    val modelKey: String,
    /** SYS → AUDIO's sound card volume (emulator_settings). */
    val soundCardVolumeKey: String,
    /** VIEW → VIDEO's mode before one is chosen. */
    val defaultVideoMode: VideoModeChoice
)
