package com.pocket6502.core.settings

/**
 * Every settings migration step, oldest first. Rules (SETTINGS_MIGRATIONS_DESIGN.md):
 *
 * 1. Only add, never edit a released step; fix one by adding another.
 * 2. Number them 1, 2, 3, … in order; never renumber or remove.
 * 3. Harmless on empty settings and safe to run twice.
 * 4. Delete the old key once its value has moved.
 * 5. Literal key names and values only; no app code or constants that may change.
 * 6. Settings only; no disks, save states or other files.
 */
object SettingsMigrationSteps {
    val ALL: List<SettingsMigration> = listOf(
        SettingsMigration(
            version = 1,
            description = "Full keyboard opacity: index 0/1/2 → percent 50/70/90"
        ) { stores ->
            val input = stores.file("input_system")
            if (input.contains("full_keyboard_opacity_index")) {
                if (!input.contains("full_keyboard_opacity_percent")) {
                    val percent = when (input.getInt("full_keyboard_opacity_index", 2)) {
                        0 -> 50
                        1 -> 70
                        else -> 90
                    }
                    input.putInt("full_keyboard_opacity_percent", percent)
                }
                input.remove("full_keyboard_opacity_index")
            }
        },
        SettingsMigration(
            version = 2,
            description = "Input mode CUSTOM renamed TOUCHSCREEN (input_mode, full_return_mode)"
        ) { stores ->
            val input = stores.file("input_system")
            for (key in listOf("input_mode", "full_return_mode")) {
                if (input.getString(key) == "CUSTOM") input.putString(key, "TOUCHSCREEN")
            }
        },
        SettingsMigration(
            version = 3,
            description = "Hints: off for users from before hints (on for new installs)"
        ) { stores ->
            // Every launch saves input_mode, so it's there for anyone who has
            // used the app; a new install runs this on empty settings.
            val input = stores.file("input_system")
            if (input.contains("input_mode") && !input.contains("hints_enabled")) {
                input.putBoolean("hints_enabled", false)
            }
        }
    )
}
