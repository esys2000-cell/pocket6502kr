package com.pocket6502.apple.core

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.rainbowdev.pocket.core.settings.SettingsFiles

/**
 * [SystemDiskStore] on the app's settings and the user's files (the content
 * resolver). The setting is Apple's own, so it's kept here, beside the
 * shared ones ([com.rainbowdev.pocket.core.settings.SettingsFiles]):
 *
 * | Setting | File | Key | Default |
 * |---|---|---|---|
 * | IIgs System disk (disk browser, GS/OS row) | disk_library | iigs_system_disk_uri / _name / _path | none |
 */
class AppSystemDiskStore(private val context: Context) : SystemDiskStore {
    private val prefs = SettingsFiles.open(context, SettingsFiles.DISK)

    /**
     * The GS/OS disk the IIgs starts a game that can't start itself with
     * (IIGS_DESIGN.md section 7). Null: none chosen. The file may since have
     * gone; the start checks.
     */
    override var chosen: IigsSystemDisk.Ref?
        get() {
            val uri = prefs.getString(URI, null) ?: return null
            val name = prefs.getString(NAME, null) ?: return null
            return IigsSystemDisk.Ref(uri, name, prefs.getString(PATH, null))
        }
        set(value) = prefs.edit().apply { write(value) }.apply()

    private fun SharedPreferences.Editor.write(value: IigsSystemDisk.Ref?) {
        if (value == null) {
            remove(URI); remove(NAME); remove(PATH)
        } else {
            putString(URI, value.uri)
            putString(NAME, value.name)
            if (value.folderPath == null) remove(PATH) else putString(PATH, value.folderPath)
        }
    }

    override fun kindOf(uri: String, name: String): IigsSystemDisk.Kind? {
        val fd = open(uri) ?: return null
        // The stream owns the descriptor: closing it closes the descriptor.
        return ParcelFileDescriptor.AutoCloseInputStream(fd).channel.use { channel ->
            IigsSystemDisk.kindOf(name, channel)
        }
    }

    override fun canOpen(uri: String): Boolean = open(uri)?.use { true } == true

    private fun open(uri: String): ParcelFileDescriptor? =
        runCatching { context.contentResolver.openFileDescriptor(Uri.parse(uri), "r") }.getOrNull()

    private companion object {
        /** The keys, in the disk library's settings file. Changing one loses the setting. */
        const val URI = "iigs_system_disk_uri"
        const val NAME = "iigs_system_disk_name"
        const val PATH = "iigs_system_disk_path"
    }
}
