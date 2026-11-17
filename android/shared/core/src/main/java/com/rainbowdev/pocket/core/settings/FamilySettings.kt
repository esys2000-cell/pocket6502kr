package com.rainbowdev.pocket.core.settings

/**
 * Where a family stores its answers to the settings only some families
 * have ([AppMachineSettingsStore]); the rest are the app's. A stored name
 * never changes: that would lose the setting.
 */
class FamilySettings(
    /** SYS → AUDIO's sound card volume (emulator_settings); null when no model has a sound card. */
    val soundCardVolumeKey: String? = null
)
