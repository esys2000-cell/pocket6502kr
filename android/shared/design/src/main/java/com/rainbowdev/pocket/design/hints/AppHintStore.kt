package com.rainbowdev.pocket.design.hints

import android.content.Context
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/**
 * [HintStore] in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | HELP → HINTS on | input_system | hints_enabled | on |
 * | Hints already shown ([HintId.key]) | input_system | hints_seen | none |
 */
class AppHintStore(context: Context) : HintStore {
    private val input = SettingsFiles.open(context, SettingsFiles.INPUT)

    /** On for everyone, new installs and updates alike, until switched off in HELP → HINTS. */
    override var enabled: Boolean
        get() = input.getBoolean(ENABLED, true)
        set(value) = input.save { putBoolean(ENABLED, value) }

    override var seen: Set<String>
        get() = input.getStringSet(SEEN, null)?.toSet().orEmpty()
        set(value) = input.save { putStringSet(SEEN, value.toSet()) }

    private companion object {
        // Changing a key loses that setting unless a migration step moves it.
        const val ENABLED = "hints_enabled"
        const val SEEN = "hints_seen"
    }
}
