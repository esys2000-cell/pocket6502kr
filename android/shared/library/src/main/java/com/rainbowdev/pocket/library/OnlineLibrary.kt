package com.rainbowdev.pocket.library

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.documentfile.provider.DocumentFile

/**
 * An online library an app has (SHARED_MODULES_DESIGN.md section 4.15):
 * the library pane's button for it, and the browser that opens beside the
 * pane and downloads into the disk folder. An app without one passes null,
 * and its build has no network code.
 */
interface OnlineLibrary {
    /** The button's name. */
    val name: String

    /** Clears what downloads left half-done; run once as the app starts. */
    suspend fun cleanupTemporaryFiles(context: Context)

    /**
     * The browser, in [modifier]'s space, while [visible]; it downloads into
     * [downloadFolder], calls [onRefreshFolder] when the folder has new
     * files, and [onClose] when it's closed.
     */
    @Composable
    fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DocumentFile?,
        onRefreshFolder: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier
    )
}

/** The app's [OnlineLibrary], null when it has none, given to every screen by the activity. */
val LocalOnlineLibrary = staticCompositionLocalOf<OnlineLibrary?> { error("no OnlineLibrary provided") }
