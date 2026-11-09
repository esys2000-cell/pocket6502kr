package com.pocket6502.roms

import android.content.Context
import android.net.Uri
import com.pocket6502.core.settings.SettingsFiles
import com.pocket6502.core.settings.save

/**
 * The folder ROMs were last imported from, in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | ROM folder | rom_library | rom_folder_uri | none |
 */
class AppRomFolderStore(context: Context) {
    private val rom = SettingsFiles.open(context, SettingsFiles.ROM)

    var romFolderUri: Uri?
        get() = rom.getString(ROM_FOLDER, null)?.let { Uri.parse(it) }
        set(value) = rom.save { if (value == null) remove(ROM_FOLDER) else putString(ROM_FOLDER, value.toString()) }

    private companion object {
        // Changing it loses the setting unless a migration step moves it.
        const val ROM_FOLDER = "rom_folder_uri"
    }
}
