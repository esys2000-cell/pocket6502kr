package com.pocket6502.core

import androidx.compose.ui.unit.dp

object Pocket6502Constants {
    const val VIEWPORT_WIDTH = 560
    const val VIEWPORT_HEIGHT = 384
    const val DISK_ACTIVITY_POLL_MS = 250L
    const val DEBOUNCE_SAVE_MS = 250L
    const val MAX_BOOKMARKS = 128
    const val PREFS_INPUT_SYSTEM = "input_system"
    const val PREFS_EMULATOR_SETTINGS = "emulator_settings"
    const val PREFS_DISK_LIBRARY = "disk_library"
    val VIEWPORT_SCALE_RANGE = 0.65f..1f
    val MENU_WIDTH = 252.dp
    val TOOLBAR_HEIGHT = 36.dp

    // --- Machine settings ---
    // The speed limits are not here: the core owns them (jni_bridge.cpp, from
    // AppleWin's SPEED_MAX) and MachineController.speedLimits reads them.
    /** Speed menu choices; any outside the core's limits are left out at run time. */
    val SPEED_PRESETS = listOf(50, 100, 200, 300)
    const val DEFAULT_SPEED_PERCENT = 100
    const val DEFAULT_VOLUME_PERCENT = 50
    /** Every 0–100 % setting: volumes, haptic strength, shader sliders. */
    val PERCENT_RANGE = 0..100

    // --- Save states ---
    /** Save-slot picture: half the 560×384 screen. */
    const val SAVE_THUMB_WIDTH = 280
    const val SAVE_THUMB_HEIGHT = 192
    const val SAVE_THUMB_JPEG_QUALITY = 85

    /** How often paste checks whether the machine has taken all the text. */
    const val PASTE_POLL_MS = 100L

    /** Largest custom-controls profile file IMPORT reads (1 MB). */
    const val MAX_PROFILE_IMPORT_BYTES = 1_048_576

    /** Longest text the search boxes (library, profiles) take. */
    const val MAX_SEARCH_LENGTH = 80
}
