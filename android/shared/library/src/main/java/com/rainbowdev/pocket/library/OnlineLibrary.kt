package com.rainbowdev.pocket.library

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.media.DiskPlace

/**
 * An online library an app has (SHARED_MODULES_DESIGN.md sections 4.15 and
 * 9.13): the library pane's button for it, and the browser that opens beside
 * the pane and downloads into the disk folder. An app has any number, each
 * with its button on every machine; one without any has no network code.
 */
interface OnlineLibrary {
    /** The button's name, with its machine's: "Asimov (Apple II)". */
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
        downloadFolder: DiskPlace?,
        onRefreshFolder: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier
    )
}

/** The app's [OnlineLibrary]s, none when it has no network code, given to every screen by the activity. */
val LocalOnlineLibraries = staticCompositionLocalOf<List<OnlineLibrary>> { error("no online libraries provided") }
