package com.pocket6502.core

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.pocket6502.core.settings.PreferencesManager

/** [SystemDiskStore] on the app's settings and the user's files (the content resolver). */
class AppSystemDiskStore(
    private val context: Context,
    private val prefs: PreferencesManager
) : SystemDiskStore {
    override var chosen: IigsSystemDisk.Ref?
        get() = prefs.iigsSystemDisk
        set(value) { prefs.iigsSystemDisk = value }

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
}
