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
     * [downloadFolder], calls [onSaved] with each download's files once
     * they're in the folder, and [onClose] when it's closed.
     */
    @Composable
    fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DiskPlace?,
        onSaved: (DownloadSaved) -> Unit,
        onClose: () -> Unit,
        modifier: Modifier
    )
}

/**
 * One download, saved: [files] went into [folder], as named there (a zip's
 * disks, each its own file; empty when every disk in it was the user's
 * already). Files that came together share a card ([LibraryEdits.downloads]).
 */
data class DownloadSaved(val folder: DiskPlace, val files: List<String>) {
    /** Several files: they share a card. One is a card on its own already. */
    val sharesACard: Boolean get() = files.size > 1
}

/** The app's [OnlineLibrary]s, none when it has no network code, given to every screen by the activity. */
val LocalOnlineLibraries = staticCompositionLocalOf<List<OnlineLibrary>> { error("no online libraries provided") }
