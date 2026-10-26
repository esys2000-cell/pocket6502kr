package com.pocket6502.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.pocket6502.ui.components.ConfirmDialog
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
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
import androidx.compose.ui.platform.LocalContext
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.SaveStateDisks.Check as BookmarkLaunchCheck
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.ui.components.SlideOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

    // EXPORT DISKS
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
                when (val check = emulator.prepareBookmarkLaunch(bookmark)) {
                    BookmarkLaunchCheck.Ready -> launch.value(bookmark, false, emptyList())
                    is BookmarkLaunchCheck.NeedsConfirmation -> pendingRollback = bookmark to check
                    is BookmarkLaunchCheck.Error -> Toast.makeText(context, check.message, Toast.LENGTH_LONG).show()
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
                when (val check = emulator.checkDiskExport(bookmark)) {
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
        when (val result = emulator.exportDisks(items)) {
            is SaveStateDiskExporter.Result.Saved -> Toast.makeText(
                context,
                if (result.count == 1) "Saved 1 disk to your folder" else "Saved ${result.count} disks to your folder",
                Toast.LENGTH_SHORT
            ).show()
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
 * The save list (with the last session first, as LAST SESSION), resuming
 * the last session at once when ON START says so, and the questions loading,
 * exporting or turning session saving off asks.
 */
@Composable
fun SaveStatesOverlays(
    state: SaveStatesState,
    emulator: EmulatorViewModel,
    resumeAtOnce: GameBookmark?,
    sessionOffQuestion: GameBookmark?
) {
    val allSaves by emulator.bookmarkManager.saves.collectAsState()
    val session by emulator.bookmarkManager.session.collectAsState()
    val shown = remember(allSaves, session, state.filter) {
        val names = state.filter
        val all = listOfNotNull(session) + allSaves.orEmpty()
        if (names == null) all else all.filter { b ->
            b.diskName in names || b.disk2Name in names || b.hdName in names || b.bootDisk in names
        }
    }

    SlideOverlay(visible = state.visible) {
        BookmarksOverlay(
            bookmarks = shown,
            lastSessionId = session?.id,
            onLaunch = state::launchFromList,
            onExportDisks = state::export,
            onDelete = { bookmark -> emulator.deleteSave(bookmark.id) },
            onClose = state::close
        )
    }

    // ON START: RESUME AT ONCE. Same path as CONTINUE, so changed disks
    // still ask ROLL BACK DISK? before anything runs.
    val context = LocalContext.current
    LaunchedEffect(resumeAtOnce) {
        val session = resumeAtOnce ?: return@LaunchedEffect
        emulator.consumeResumeOffer()
        Toast.makeText(context, "Resuming ${session.gameDisplayName}", Toast.LENGTH_SHORT).show()
        state.requestLaunch(session)
    }

    sessionOffQuestion?.let { session ->
        SessionOffDialog(
            session = session,
            onKeep = { emulator.answerSessionOff(keep = true) },
            onDelete = { emulator.answerSessionOff(keep = false) },
            onCancel = { emulator.answerSessionOff(keep = null) }
        )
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
        append(if (single) "This disk file is already in your folder:" else "These disk files are already in your folder:")
        existing.forEach { append("\n  ").append(it) }
        append("\n\n")
        append(
            if (single) {
                "It'll be replaced with the disk from this save state (saved $savedTime). " +
                    "Any newer changes in that file will be lost."
            } else {
                "They'll be replaced with the disks from this save state (saved $savedTime). " +
                    "Any newer changes in those files will be lost."
            }
        )
    }
    // Long names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = if (single) "REPLACE DISK FILE?" else "REPLACE DISK FILES?",
        content = {
            Text(
                text = text,
                color = Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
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
            "Loading it will replace the disk with the copy from the saved-state. " +
                "Any newer changes on the disk will be lost."
        } else {
            "Loading it will replace the disks with the copies from the saved-state. " +
                "Any newer changes on the disks will be lost."
        }
    }
    if (missing.isNotEmpty()) {
        val single = missing.size == 1
        paragraphs += "${names(missing)} ${if (single) "is" else "are"} no longer in your " +
            "disk folder (moved, renamed or deleted)."
        paragraphs += if (single) {
            "This save state has its own private copy of the disk, so you can still play. " +
                "Anything written to the disk will only be saved to this private copy."
        } else {
            "This save state has its own private copies of the disks, so you can still play. " +
                "Anything written to the disks will only be saved to these private copies."
        }
    }
    val title = when {
        changed.isEmpty() && missing.size == 1 -> "DISK FILE NOT FOUND"
        changed.isEmpty() -> "DISK FILES NOT FOUND"
        missing.isEmpty() && changed.size == 1 -> "ROLL BACK DISK?"
        missing.isEmpty() -> "ROLL BACK DISKS?"
        else -> "CHECK DISKS"
    }
    // Long disk names wrap; the message scrolls so the buttons stay on screen.
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = title,
        content = {
            Text(
                text = paragraphs.joinToString("\n\n"),
                color = Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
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
