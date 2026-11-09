package com.rainbowdev.pocket.controls

import android.content.Context
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/**
 * Custom controls in the app's settings: each keyboard's profile in use,
 * and the controllers already asked about.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Active custom profile | input_system | custom_active_profile_<keyboard> | none |
 * | Controllers already asked about (each is asked about once) | input_system | controllers_asked | none |
 */
class AppControlsStore(context: Context) {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    /** The custom profile in use for [keyboard], or null for none. */
    fun activeCustomProfileId(keyboard: KeyboardLayout): String? =
        input.getString(SettingsFiles.keyboardKey(ACTIVE_PROFILE_PREFIX, keyboard), null)

    fun setActiveCustomProfileId(keyboard: KeyboardLayout, profileId: String?) {
        val key = SettingsFiles.keyboardKey(ACTIVE_PROFILE_PREFIX, keyboard)
        input.save { if (profileId == null) remove(key) else putString(key, profileId) }
    }

    /** The controllers ([ConnectedPad.identity]) the "Controller found" dialog has asked about. */
    var controllersAsked: Set<String>
        get() = input.getStringSet(CONTROLLERS_ASKED, null)?.toSet().orEmpty()
        set(value) = input.save { putStringSet(CONTROLLERS_ASKED, value.toSet()) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val ACTIVE_PROFILE_PREFIX = "custom_active_profile_"
        const val CONTROLLERS_ASKED = "controllers_asked"
    }
}
