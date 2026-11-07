package com.pocket6502.core

import androidx.compose.ui.unit.dp

object Pocket6502Constants {
    /** The online help (docs/help.html, published by GitLab Pages). */
    const val HELP_URL = "https://rainbowdev-studio.gitlab.io/pocket6502/help.html"
    const val VIEWPORT_WIDTH = 560
    const val VIEWPORT_HEIGHT = 384
    const val DISK_ACTIVITY_POLL_MS = 250L
    const val DEBOUNCE_SAVE_MS = 250L
    const val MAX_BOOKMARKS = 128
    val VIEWPORT_SCALE_RANGE = 0.65f..1f
    val MENU_WIDTH = 252.dp
    val TOOLBAR_HEIGHT = 36.dp

    // --- Machine settings ---
    // The speeds are not here: each machine's are in MachineSpeeds, and the
    // engines own their limits (MachineController.speedLimits).
    const val DEFAULT_VOLUME_PERCENT = 50
    /** Every 0–100 % setting: volumes, haptic strength, shader sliders. */
    val PERCENT_RANGE = 0..100

    // --- Save states ---
    /** Save-slot picture: half the 560×384 screen high; its width follows the frame (writeScreenThumbnail). */
    const val SAVE_THUMB_HEIGHT = 192
    const val SAVE_THUMB_JPEG_QUALITY = 85

    /** How often paste checks whether the machine has taken all the text. */
    const val PASTE_POLL_MS = 100L

    /** Largest custom-controls profile file IMPORT reads (1 MB). */
    const val MAX_PROFILE_IMPORT_BYTES = 1_048_576

    /** Longest text a FIND box takes ([FindState]). */
    const val MAX_SEARCH_LENGTH = 80
}
