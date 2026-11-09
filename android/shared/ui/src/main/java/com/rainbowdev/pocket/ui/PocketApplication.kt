package com.rainbowdev.pocket.ui

import android.app.Application
import android.content.Context
import android.util.Log
import com.rainbowdev.pocket.core.AppConfig
import com.rainbowdev.pocket.core.settings.AndroidSettingsStores
import com.rainbowdev.pocket.core.settings.SettingsMigration
import com.rainbowdev.pocket.core.settings.SettingsMigrations
import com.rainbowdev.pocket.design.hints.HintCatalogs
import com.rainbowdev.pocket.design.hints.PlacedHint
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.media.DiskSlotManager

/**
 * Each app's Application: its [config], its [onlineLibrary] and its
 * [family], built once, with the [hints], the settings and the drives
 * everything else shares. The screens' owners take them from here.
 */
abstract class PocketApplication : Application() {

    abstract val config: AppConfig

    /** Its features' own hints, placed among the shared and the family's ([HintCatalogs]). */
    protected abstract val featureHints: List<PlacedHint>

    /** Its online library, null when it has none (SHARED_MODULES_DESIGN.md section 4.15). */
    abstract val onlineLibrary: OnlineLibrary?

    /** Its settings' history: every step that converts settings older versions saved, numbered 1, 2, 3, …. */
    protected abstract val settingsSteps: List<SettingsMigration>

    lateinit var family: MachineFamily
        private set

    /** Each of its machines' hints, in that machine's words. */
    lateinit var hints: HintCatalogs
        private set

    lateinit var settings: AppSettings
        private set

    lateinit var diskSlotManager: DiskSlotManager
        private set

    protected abstract fun createFamily(context: Context): MachineFamily

    override fun onCreate() {
        super.onCreate()
        // Before anything reads a setting: convert ones saved by older versions.
        SettingsMigrations.runPending(AndroidSettingsStores(this), config.versionName, settingsSteps) { message, error ->
            if (error == null) Log.i(LOG_TAG, message) else Log.w(LOG_TAG, message, error)
        }
        family = createFamily(this)
        hints = HintCatalogs(listOf(HintCatalogs.Family(family.models, family.hints)), featureHints)
        settings = AppSettings(this, family.settings)
        diskSlotManager = DiskSlotManager(this, family.slots)
    }

    private companion object {
        const val LOG_TAG = "PocketSettings"
    }
}
