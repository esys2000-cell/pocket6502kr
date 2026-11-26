package com.rainbowdev.pocket.library

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.media.DiskPlace

/**
 * An online library an app has (SHARED_MODULES_DESIGN.md sections 4.15 and
 * 9.13): its row in ONLINE LIBRARIES ([OnlineLibraryList]), and the browser
 * that opens beside the pane and downloads into the disk folder. An app has
 * any number, all behind the pane's one ONLINE LIBRARIES button on every
 * machine; one without any has no network code.
 */
interface OnlineLibrary {
    /** The machine its files are for: its row's name ("APPLE II"), first while it's the one running. */
    val family: ModelFamily

    /** The sites it downloads from, credited on its row: "Asimov". */
    val sites: List<String>

    /** Clears what downloads left half-done; run once as the app starts. */
    suspend fun cleanupTemporaryFiles(context: Context)

    /**
     * The browser, in [modifier]'s space, while [visible]; it downloads into
     * [downloadFolder], calls [onSaved] with each download's files once
     * they're in the folder, [onUp] for its top's "..", back to ONLINE
     * LIBRARIES, and [onClose] when it's closed. Leaving it either way stops
     * its downloads.
     */
    @Composable
    fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DiskPlace?,
        onSaved: (DownloadSaved) -> Unit,
        onUp: () -> Unit,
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

/** The app's [OnlineLibrary]s, in its order, none when it has no network code, given to every screen by the activity. */
val LocalOnlineLibraries = staticCompositionLocalOf<List<OnlineLibrary>> { error("no online libraries provided") }

/** ONLINE LIBRARIES' order: [libraries] for the [running] machine first, then the rest, each in the app's order. */
fun onlineLibrariesInOrder(libraries: List<OnlineLibrary>, running: ModelFamily?): List<OnlineLibrary> =
    libraries.sortedBy { it.family != running }
