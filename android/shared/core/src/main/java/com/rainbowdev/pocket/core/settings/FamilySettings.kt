package com.rainbowdev.pocket.core.settings

/**
 * Where a family's answers to the settings every family has are stored
 * ([AppMachineSettingsStore]). A setting only the family has, it keeps
 * itself. A stored name never changes: that would lose the setting.
 */
class FamilySettings(
    /** The machine last chosen (input_system). */
    val modelKey: String,
    /** SYS → AUDIO's sound card volume (emulator_settings); null when no model has a sound card. */
    val soundCardVolumeKey: String? = null
)
