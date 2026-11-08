package com.pocket6502

import android.app.Application
import android.util.Log
import com.pocket6502.core.AppConfig
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.KegsBridge
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.core.settings.AndroidSettingsStores
import com.pocket6502.core.settings.SettingsMigrations
import com.pocket6502.disk.DiskSlotManager
import java.io.File

class Pocket6502Application : Application() {

    val config = AppConfig(
        appName = "POCKET6502",
        versionName = BuildConfig.VERSION_NAME,
        helpUrl = "https://rainbowdev-studio.gitlab.io/pocket6502/help.html",
        bundledRoms = BuildConfig.BUNDLED_ROMS,
        // The same as the manifest's intent filters for opening a profile.
        profileMimeType = "application/vnd.pocket6502.profile+json",
        profileExtension = ".pocket6502profile"
    )

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var diskSlotManager: DiskSlotManager
        private set

    override fun onCreate() {
        super.onCreate()
        // Before anything reads a setting: convert ones saved by older versions.
        SettingsMigrations.runPending(AndroidSettingsStores(this), config.versionName) { message, error ->
            if (error == null) Log.i(LOG_TAG, message) else Log.w(LOG_TAG, message, error)
        }
        preferencesManager = PreferencesManager(this)
        diskSlotManager = DiskSlotManager(this, AppleSlots.ALL)
        // The IIgs's own files (config.kegs with battery RAM, kegs.log).
        // Only a path: libkegs.so isn't loaded until the IIgs first starts.
        KegsBridge.dataDirectory = File(filesDir, "kegs").absolutePath
    }

    private companion object {
        const val LOG_TAG = "Pocket6502Settings"
    }
}
