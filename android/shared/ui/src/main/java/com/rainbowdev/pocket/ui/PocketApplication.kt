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
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.media.DiskSlotManager
import com.rainbowdev.pocket.media.DocumentUserFiles
import com.rainbowdev.pocket.media.Drives
import com.rainbowdev.pocket.roms.RomDownloads

/**
 * Each app's Application: its [config], its [onlineLibraries] and its
 * [machines], built once, with the [hints], the settings and the drives
 * everything else shares. The screens' owners take them from here.
 */
abstract class PocketApplication : Application() {

    abstract val config: AppConfig

    /** Its features' own hints, placed among the shared and the family's ([HintCatalogs]). */
    protected abstract val featureHints: List<PlacedHint>

    /** Its online libraries, none in a build without network code (SHARED_MODULES_DESIGN.md sections 4.15 and 9.13). */
    abstract val onlineLibraries: List<OnlineLibrary>

    /** Fetches the files ROM SETUP's GET asks for; null in a build without network code (no GET). */
    abstract val romDownloads: RomDownloads?

    /** Its settings' history: every step that converts settings older versions saved, numbered 1, 2, 3, …. */
    protected abstract val settingsSteps: List<SettingsMigration>

    lateinit var machines: AppMachines
        private set

    /** Each of its machines' hints, in that machine's words. */
    lateinit var hints: HintCatalogs
        private set

    lateinit var settings: AppSettings
        private set

    /** The app's drives: kept across its screens, as a machine's disks are. */
    lateinit var drives: Drives
        private set

    /** Its machine families, the first the app's own: its default model and settings ([AppMachines]). */
    protected abstract fun createFamilies(context: Context): List<MachineFamily>

    override fun onCreate() {
        super.onCreate()
        // Before anything reads a setting: convert ones saved by older versions.
        SettingsMigrations.runPending(AndroidSettingsStores(this), config.versionName, settingsSteps) { message, error ->
            if (error == null) Log.i(LOG_TAG, message) else Log.w(LOG_TAG, message, error)
        }
        machines = AppMachines(createFamilies(this))
        hints = HintCatalogs(machines.families.map { HintCatalogs.Family(it.machines.models, it.hints) }, featureHints)
        settings = AppSettings(this, machines.settings)
        drives = DiskSlotManager(filesDir, DocumentUserFiles(contentResolver), machines.slots)
    }

    private companion object {
        const val LOG_TAG = "PocketSettings"
    }
}
