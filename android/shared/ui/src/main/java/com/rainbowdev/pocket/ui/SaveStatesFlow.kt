package com.rainbowdev.pocket.ui

import android.content.Context
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.saves.SaveStateDiskExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.rainbowdev.pocket.saves.SaveStateDisks.Check as BookmarkLaunchCheck

/**
 * The save states screen (▶ LOAD, a card's LOAD SAVE, CONTINUE) and what
 * loading or exporting a save asks on the way: rolling back changed disks,
 * replacing files on export. While any of it is showing the game stays paused
 * ([busy]).
 *
 * [launch] restores the save's controls on the screen and loads it.
 */
@Stable
class SaveStatesState(
    private val emulator: EmulatorViewModel,
    private val scope: CoroutineScope,
    private val context: Context,
    private val launch: State<(GameBookmark, allowRollback: Boolean, confirmedMissing: List<String>) -> Unit>
) {
    /** The save list is showing. */
    var visible by mutableStateOf(false); private set
    /** Disk names a card's LOAD SAVE shows saves of; null for all of them. */
    var filter by mutableStateOf<Set<String>?>(null); private set

    /** A launch in progress: checking disks, or waiting for the rollback answer. */
    var preparing by mutableStateOf(false); private set
    var pendingRollback by mutableStateOf<Pair<GameBookmark, BookmarkLaunchCheck.NeedsConfirmation>?>(null); private set

    // EXPORT FILES
    var exporting by mutableStateOf(false); private set
    var pendingReplace by mutableStateOf<Pair<GameBookmark, SaveStateDiskExporter.Check.Ready>?>(null); private set
    var exportProblem by mutableStateOf<String?>(null); private set

    /** Something here wants the game paused. */
    val busy: Boolean get() = visible || preparing || pendingRollback != null

    fun showAll() { filter = null; visible = true }
    fun showFor(diskNames: Set<String>) { filter = diskNames; visible = true }
    fun close() { visible = false }

    /** Picked from the list: pause first, so the disk check sees disks the game can't change. */
    fun launchFromList(bookmark: GameBookmark) {
        preparing = true
        visible = false
        scope.launch {
            delay(LIST_CLOSE_MS)
            requestLaunch(bookmark)
        }
    }

    /** Checks the save's disks, asks if they'd be rolled back, then loads it. */
    fun requestLaunch(bookmark: GameBookmark) {
        preparing = true
        scope.launch {
            try {
                when (val check = emulator.saveStates.prepareLaunch(bookmark)) {
                    BookmarkLaunchCheck.Ready -> launch.value(bookmark, false, emptyList())
                    is BookmarkLaunchCheck.NeedsConfirmation -> pendingRollback = bookmark to check
                    is BookmarkLaunchCheck.Error -> context.toast(check.message, long = true)
                }
            } finally {
                preparing = false
            }
        }
    }

    fun confirmRollback() {
        val (bookmark, check) = pendingRollback ?: return
        pendingRollback = null
        launch.value(bookmark, true, check.missing)
    }

    fun cancelRollback() { pendingRollback = null }

    fun export(bookmark: GameBookmark) {
        if (exporting) return
        exporting = true
        scope.launch {
            try {
                when (val check = emulator.saveStates.checkExport(bookmark)) {
                    is SaveStateDiskExporter.Check.Problem -> exportProblem = check.message
                    is SaveStateDiskExporter.Check.Ready ->
                        if (check.existing.isEmpty()) runExport(check.items) else pendingReplace = bookmark to check
                }
            } finally {
                exporting = false
            }
        }
    }

    fun confirmReplace() {
        val (_, check) = pendingReplace ?: return
        pendingReplace = null
        scope.launch { runExport(check.items) }
    }

    fun cancelReplace() { pendingReplace = null }
    fun dismissExportProblem() { exportProblem = null }

    private suspend fun runExport(items: List<SaveStateDiskExporter.Item>) {
        when (val result = emulator.saveStates.export(items)) {
            is SaveStateDiskExporter.Result.Saved -> context.toast(
                if (result.count == 1) "Saved 1 file to your folder" else "Saved ${result.count} files to your folder"
            )
            is SaveStateDiskExporter.Result.Problem -> exportProblem = result.message
        }
        // The disk library re-lists its folder when opened, so new files show there.
    }

    private companion object {
        /** Lets the list slide away before the disk check (and its dialogs) starts. */
        const val LIST_CLOSE_MS = 300L
    }
}

@Composable
fun rememberSaveStatesState(
    emulator: EmulatorViewModel,
    scope: CoroutineScope,
    launch: (GameBookmark, allowRollback: Boolean, confirmedMissing: List<String>) -> Unit
): SaveStatesState {
    val context = LocalContext.current
    val latestLaunch = rememberUpdatedState(launch)
    return remember(emulator, scope) { SaveStatesState(emulator, scope, context, latestLaunch) }
}

/**
 * The save list (with the last session first, as AUTOSAVE SESSION), resuming
 * the last session at once when AUTOSAVE SESSION says so, and the questions loading
 * or exporting asks.
 */
@Composable
fun SaveStatesOverlays(
    state: SaveStatesState,
    emulator: EmulatorViewModel,
    resumeAtOnce: GameBookmark?
) {
    val allSaves by emulator.saveStates.savedGames.collectAsState()
    val session by emulator.saveStates.lastSession.collectAsState()
    val shown = remember(allSaves, session, state.filter) {
        val names = state.filter
        val all = listOfNotNull(session) + allSaves.orEmpty()
        if (names == null) all else all.filter { b ->
            b.media.values.any { it.name in names } || b.bootDisk in names
        }
    }

    SlideOverlay(visible = state.visible) {
        BookmarksOverlay(
            bookmarks = shown,
            slots = emulator.slots,
            lastSessionId = session?.id,
            onLaunch = state::launchFromList,
            onExportDisks = state::export,
            onDelete = { bookmark -> emulator.saveStates.delete(setOf(bookmark.id)) },
            onDeleteMany = emulator.saveStates::delete,
            onClose = state::close
        )
    }

    // AUTOSAVE SESSION: AUTO RESUME. Same path as CONTINUE, so changed disks
    // still ask ROLL BACK DISK? before anything runs.
    val context = LocalContext.current
    LaunchedEffect(resumeAtOnce) {
        val resuming = resumeAtOnce ?: return@LaunchedEffect
        emulator.saveStates.closeSessionOffer()
        context.toast("Resuming ${resuming.gameDisplayName}")
        state.requestLaunch(resuming)
    }


    state.pendingRollback?.let { (bookmark, check) ->
        BookmarkDiskDialog(
            savedAt = bookmark.createdAt ?: bookmark.lastPlayed,
            changed = check.changed,
            missing = check.missing,
            onConfirm = state::confirmRollback,
            onDismiss = state::cancelRollback
        )
    }

    state.pendingReplace?.let { (bookmark, check) ->
        ReplaceDiskFilesDialog(
            savedAt = bookmark.createdAt ?: bookmark.lastPlayed,
            existing = check.existing,
            onConfirm = state::confirmReplace,
            onDismiss = state::cancelReplace
        )
    }

    state.exportProblem?.let { message ->
        MessageDialog(message = message, onDismiss = state::dismissExportProblem)
    }
}

@Composable
internal fun ReplaceDiskFilesDialog(
    savedAt: Long,
    existing: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val savedTime = java.text.SimpleDateFormat("d MMM yyyy 'at' h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(savedAt))
    val single = existing.size == 1
    val text = buildString {
        append(if (single) "This file is already in your folder:" else "These files are already in your folder:")
        existing.forEach { append("\n  ").append(it) }
        append("\n\n")
        append(
            if (single) {
                "It'll be replaced with the copy from this save state (saved $savedTime). " +
                    "Any newer changes in that file will be lost."
            } else {
                "They'll be replaced with the copies from this save state (saved $savedTime). " +
                    "Any newer changes in those files will be lost."
            }
        )
    }
    // Long names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = if (single) "REPLACE FILE?" else "REPLACE FILES?",
        content = {
            Text(
                text = text,
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = PocketTheme.fontFamily,
                modifier = Modifier
                    .heightIn(max = maxMessageHeight)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmLabel = "REPLACE",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
internal fun BookmarkDiskDialog(
    savedAt: Long,
    changed: List<String>,
    missing: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val savedTime = java.text.SimpleDateFormat("d MMM yyyy 'at' h:mm a", java.util.Locale.getDefault())
        .format(java.util.Date(savedAt))
    fun names(list: List<String>) = list.joinToString(" and ") { "\"$it\"" }
    val paragraphs = mutableListOf<String>()
    if (changed.isNotEmpty()) {
        val single = changed.size == 1
        paragraphs += "This save state was made on $savedTime.\n" +
            "${names(changed)} ${if (single) "has" else "have"} changed since then."
        paragraphs += if (single) {
            "Loading it will replace the file with the copy from the save state. " +
                "Any newer changes in it will be lost."
        } else {
            "Loading it will replace the files with the copies from the save state. " +
                "Any newer changes in them will be lost."
        }
    }
    if (missing.isNotEmpty()) {
        val single = missing.size == 1
        paragraphs += "${names(missing)} ${if (single) "is" else "are"} no longer in your " +
            "library folder (moved, renamed or deleted)."
        paragraphs += if (single) {
            "This save state has its own private copy of the file, so you can still play. " +
                "Anything written to it will only be saved to this private copy."
        } else {
            "This save state has its own private copies of the files, so you can still play. " +
                "Anything written to them will only be saved to these private copies."
        }
    }
    val title = when {
        changed.isEmpty() && missing.size == 1 -> "FILE NOT FOUND"
        changed.isEmpty() -> "FILES NOT FOUND"
        missing.isEmpty() && changed.size == 1 -> "ROLL BACK FILE?"
        missing.isEmpty() -> "ROLL BACK FILES?"
        else -> "CHECK FILES"
    }
    // Long disk names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = title,
        content = {
            Text(
                text = paragraphs.joinToString("\n\n"),
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = PocketTheme.fontFamily,
                modifier = Modifier
                    .heightIn(max = maxMessageHeight)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmLabel = "PROCEED",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
