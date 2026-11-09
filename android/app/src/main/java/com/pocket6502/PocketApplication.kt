package com.pocket6502

import android.app.Application
import android.content.Context
import android.util.Log
import com.pocket6502.core.AppConfig
import com.pocket6502.core.MachineFamily
import com.pocket6502.core.settings.AndroidSettingsStores
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.core.settings.SettingsMigration
import com.pocket6502.core.settings.SettingsMigrations
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.hints.HintCatalog
import com.pocket6502.hints.HintSpec

/**
 * Each app's Application: its [config], its [hints] and its [family], built
 * once, with the settings and the drives everything else shares. The
 * screens' owners take them from here.
 */
abstract class PocketApplication : Application() {

    abstract val config: AppConfig

    /** Every hint, in priority order: the shared ones with the family's and features' ([HintCatalog.with]). */
    abstract val hints: List<HintSpec>

    /** Its settings' history: every step that converts settings older versions saved, numbered 1, 2, 3, …. */
    protected abstract val settingsSteps: List<SettingsMigration>

    lateinit var family: MachineFamily
        private set

    lateinit var preferencesManager: PreferencesManager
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
        preferencesManager = PreferencesManager(this, family.settings)
        diskSlotManager = DiskSlotManager(this, family.slots)
    }

    private companion object {
        const val LOG_TAG = "PocketSettings"
    }
}
