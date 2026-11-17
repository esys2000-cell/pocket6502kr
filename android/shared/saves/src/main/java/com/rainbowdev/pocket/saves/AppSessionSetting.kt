package com.rainbowdev.pocket.saves

import android.content.Context
import com.rainbowdev.pocket.core.settings.SettingsFiles

/**
 * [SessionSetting] in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Last session on start (SAVES → AUTOSAVE SESSION) | emulator_settings | session_on_start | [SessionOnStart.DEFAULT] |
 */
class AppSessionSetting(context: Context) : SessionSetting {
    private val emulator = SettingsFiles.open(context, SettingsFiles.EMULATOR)

    /** Written at once: it decides whether leaving saves. */
    override var mode: SessionOnStart
        get() = SessionOnStart.fromId(emulator.getString(SESSION_ON_START, null))
        set(value) { emulator.edit().putString(SESSION_ON_START, value.id).commit() }

    private companion object {
        // Changing it loses the setting unless a migration step moves it.
        const val SESSION_ON_START = "session_on_start"
    }
}
