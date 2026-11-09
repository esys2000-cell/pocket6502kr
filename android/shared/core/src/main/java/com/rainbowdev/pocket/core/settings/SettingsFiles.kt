package com.rainbowdev.pocket.core.settings

import android.content.Context
import android.content.SharedPreferences
import com.rainbowdev.pocket.core.KeyboardLayout

/**
 * The files the user's settings are kept in. Each module's store keeps its
 * own settings in them, under its own keys, and lists them. When a release
 * changes how one is saved, add a step to the app's migration steps
 * (SETTINGS_MIGRATIONS_DESIGN.md).
 *
 * Not settings, so not in a store: the save-state list (`game_bookmarks`,
 * in GameBookmarkManager) is stored data; custom profile and keyboard
 * layout files carry their own `schemaVersion`.
 *
 * Getters tidy what they read (clamp to range, unknown → default), so a bad
 * saved value never breaks the app.
 */
object SettingsFiles {
    // Changing a name loses everything saved in that file.
    const val INPUT = "input_system"
    const val EMULATOR = "emulator_settings"
    const val DISK = "disk_library"
    const val ROM = "rom_library"

    /** The settings file [name]. */
    fun open(context: Context, name: String): SharedPreferences =
        context.getSharedPreferences(name, Context.MODE_PRIVATE)

    /** [prefix] and [keyboard]'s id in lower case: "words_lists_apple_iie". */
    fun keyboardKey(prefix: String, keyboard: KeyboardLayout) = prefix + keyboard.id.lowercase()
}

/** Writes [change] in the background, as every setting is but the last session's. */
fun SharedPreferences.save(change: SharedPreferences.Editor.() -> Unit) =
    edit().apply(change).apply()
