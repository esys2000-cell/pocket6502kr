package com.pocket6502

import android.app.Application
import android.util.Log
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.core.settings.AndroidSettingsStores
import com.pocket6502.core.settings.SettingsMigrations
import com.pocket6502.disk.DiskSlotManager

class Pocket6502Application : Application() {

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var diskSlotManager: DiskSlotManager
        private set

    override fun onCreate() {
        super.onCreate()
        // Before anything reads a setting: convert ones saved by older versions.
        SettingsMigrations.runPending(AndroidSettingsStores(this), BuildConfig.VERSION_NAME) { message, error ->
            if (error == null) Log.i(LOG_TAG, message) else Log.w(LOG_TAG, message, error)
        }
        preferencesManager = PreferencesManager(this)
        diskSlotManager = DiskSlotManager(this)
    }

    private companion object {
        const val LOG_TAG = "Pocket6502Settings"
    }
}
