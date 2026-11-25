package com.pocket6502.core.settings

import com.rainbowdev.pocket.core.settings.SettingsMigration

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
            description = "SPLIT's keyboard cameras retired (zoom, scroll, padlock of each strip)"
        ) { stores ->
            // SPLIT's strips became a grid of keys, with nothing to zoom or scroll.
            val input = stores.file("input_system")
            for (strip in listOf("left", "right", "apple2plus_left", "apple2plus_right")) {
                for (part in listOf("_scale", "_horizontal_fraction", "_vertical_position", "_locked")) {
                    input.remove(strip + part)
                }
            }
        },
        SettingsMigration(
            version = 4,
            description = "SPLIT's keyboard layout choice retired (one keyboard per Apple model)"
        ) { stores ->
            val input = stores.file("input_system")
            for (family in listOf("apple_ii", "apple_iie")) input.remove("viewport_keyboard_layout_id_$family")
        },
        SettingsMigration(
            version = 5,
            description = "Input mode VIEWPORT_KEYBOARD renamed SPLIT (input_mode, full_return_mode)"
        ) { stores ->
            val input = stores.file("input_system")
            for (key in listOf("input_mode", "full_return_mode")) {
                if (input.getString(key) == "VIEWPORT_KEYBOARD") input.putString(key, "SPLIT")
            }
        },
        SettingsMigration(
            version = 6,
            description = "The model last chosen is the app's: apple_model → machine_model"
        ) { stores ->
            val input = stores.file("input_system")
            if (input.contains("apple_model")) {
                if (!input.contains("machine_model")) input.putInt("machine_model", input.getInt("apple_model", 0))
                input.remove("apple_model")
            }
        },
        SettingsMigration(
            version = 7,
            description = "The Apple II's last model is its family's, the IIgs included: apple_ii_model → apple_ii_family_model"
        ) { stores ->
            val input = stores.file("input_system")
            if (input.contains("apple_ii_model")) {
                if (!input.contains("apple_ii_family_model")) input.putInt("apple_ii_family_model", input.getInt("apple_ii_model", 0))
                input.remove("apple_ii_model")
            }
        }
    )
}
