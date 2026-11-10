package com.rainbowdev.pocket.media

import android.content.Context
import android.net.Uri
import com.rainbowdev.pocket.core.settings.SettingsFiles
import com.rainbowdev.pocket.core.settings.save

/**
 * The disk folder the user chose, in the app's settings.
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | Disk folder | disk_library | disk_folder_uri | none |
 */
class AppDiskFolderStore(context: Context) {
    private val disk = SettingsFiles.open(context, SettingsFiles.DISK)

    var diskFolderUri: Uri?
        get() = disk.getString(DISK_FOLDER, null)?.let { Uri.parse(it) }
        set(value) = disk.save { putString(DISK_FOLDER, value?.toString()) }

    private companion object {
        // Changing it loses the setting unless a migration step moves it.
        const val DISK_FOLDER = "disk_folder_uri"
    }
}
