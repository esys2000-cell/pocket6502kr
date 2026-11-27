@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.screenEntry
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.remembersFocus
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.focusPane
import com.rainbowdev.pocket.design.components.LocalFocusMemory
import com.rainbowdev.pocket.design.components.FocusRow
import com.rainbowdev.pocket.design.components.FocusMemory
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.design.FindState
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.FindBar
import com.rainbowdev.pocket.design.components.blockTouchesBehind
import com.rainbowdev.pocket.design.components.rememberUniqueKeys
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.saves.SaveStateDiskExporter
import com.rainbowdev.pocket.saves.SaveStatePicks
import com.rainbowdev.pocket.saves.SaveStateSelection

@Composable
fun BookmarksOverlay(
    bookmarks: List<GameBookmark>,
    /** The machine's slots, for the drive lines' labels. */
    slots: List<MediaSlot>,
    onLaunch: (GameBookmark) -> Unit,
    onExportDisks: (GameBookmark) -> Unit,
    onDelete: (GameBookmark) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** The last session, saved by itself on leaving: labelled AUTOSAVE SESSION. */
    lastSessionId: String? = null,
    /** SELECT → DELETE (n): these save states, at once. */
    onDeleteMany: (Set<String>) -> Unit = {}
) {
    // One save picked, or (SELECT, or a long press) several ticked: the rules are SaveStateSelection's.
    var selection by remember { mutableStateOf(SaveStateSelection.NONE) }
    var pendingDelete by remember { mutableStateOf<GameBookmark?>(null) }
    // FIND: only the saves of games (or disks) matching what's typed. The
    // selection counts just these, so nothing hidden is ever deleted.
    var find by remember { mutableStateOf(FindState()) }
    val shown = remember(bookmarks, find) {
        bookmarks.filter { find.matches(listOf(SaveStatePicks.gameOf(it)) + it.media.values.map { m -> m.name }) }
    }
    val selectedBookmark = selection.picked(shown)
    val selecting = selection.selecting
    val ticked = selection.ticked(shown)
    var pickMenuOpen by remember { mutableStateOf(false) }
    var confirmingBulk by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun endSelect() {
        selection = SaveStateSelection.NONE
        pickMenuOpen = false
    }

    // A controller: the header and the saves are one pane (▲ ▼ within it), ▼ past the last save goes to the
    // buttons under it, and ▲ from them back to the save it was on. A picking a save goes straight to RESUME.
    val list = remember { FocusMemory() }
    val listEntry = remember { FocusRequester() }
    val header = remember { FocusRow() }
    val bar = remember { FocusRow() }
    val inputMode = LocalInputModeManager.current.inputMode

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PocketTheme.colors.Background)
            .blockTouchesBehind()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            CompositionLocalProvider(LocalFocusMemory provides list) {
                Column(modifier = Modifier.weight(1f).fillMaxWidth().focusPane(listEntry, below = bar)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(32.dp).focusRow(header),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FindBar(
                            find = find,
                            onChange = { find = it },
                            placeholder = "SEARCH GAMES",
                            shown = shown.size,
                            total = bookmarks.size,
                            findModifier = Modifier.remembersFocus("find"),
                            row = header
                        ) {
                            Text(
                                if (selecting) "${ticked.size} SELECTED" else "SAVE STATES",
                                color = PocketTheme.colors.PhosphorBright,
                                fontFamily = PocketTheme.fontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "CLOSE",
                            color = PocketTheme.colors.Phosphor,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(PocketTheme.colors.DarkPanel, RoundedCornerShape(4.dp))
                                .border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(4.dp))
                                .remembersFocus("close")
                                .rowItem(header)
                                .phosphorClickable(onClick = onClose)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    if (shown.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (bookmarks.isEmpty()) "No save states yet.\nSave from the SAVES menu while playing."
                                else "No save states match \"${find.needle}\".",
                                color = PocketTheme.colors.PhosphorDim,
                                fontFamily = PocketTheme.fontFamily,
                                fontSize = 11.sp
                            )
                        }
                    } else {
                        // Save ids are read back from storage: a repeat mustn't crash the list.
                        val rowKeys = rememberUniqueKeys(shown, what = "save state") { it.id }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(shown.size, key = { rowKeys[it] }) { index ->
                                val bookmark = shown[index]
                                val isSelected = selection.isChosen(bookmark)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isSelected) PocketTheme.colors.ActiveFill else PocketTheme.colors.DarkPanelDeep
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) PocketTheme.colors.Phosphor else PocketTheme.colors.Border,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .remembersFocus("save ${rowKeys[index]}")
                                // A controller opens the screen on the newest save, not on FIND (HoldsFocus).
                                .then(if (index == 0) Modifier.screenEntry() else Modifier)
                                        .phosphorClickable(
                                            onLongClick = { selection = selection.hold(bookmark) },
                                            onLongClickLabel = if (selecting && isSelected) "Untick" else "Tick"
                                        ) {
                                            selection = selection.tap(bookmark)
                                            // A controller, having picked one save: on to RESUME (▲ comes back here).
                                            if (inputMode == InputMode.Keyboard && selection.picked(shown) == bookmark) bar.focusFirst()
                                        }
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (selecting) {
                                            SelectTick(ticked = isSelected)
                                            Spacer(Modifier.width(10.dp))
                                        }
                                        BookmarkThumbnail(
                                            thumbnailPath = bookmark.thumbnailPath,
                                            modifier = Modifier
                                                .width(100.dp)
                                                .aspectRatio(280f / 192f)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            if (bookmark.id == lastSessionId) {
                                                Text(
                                                    "AUTOSAVE SESSION",
                                                    color = PocketTheme.colors.Amber,
                                                    fontFamily = PocketTheme.fontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                bookmarkTimeLabel(bookmark),
                                                color = if (isSelected) PocketTheme.colors.PhosphorBright
                                                else PocketTheme.colors.Phosphor,
                                                fontFamily = PocketTheme.fontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            // The game that was running; the drives below
                                            // can hold another game's disk swapped in.
                                            if (bookmark.bootDisk != null) {
                                                Text(
                                                    bookmark.gameDisplayName,
                                                    color = PocketTheme.colors.PhosphorMuted,
                                                    fontFamily = PocketTheme.fontFamily,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                                )
                                                if (bookmark.noDisksInDrives) {
                                                    Text(
                                                        "Nothing in the drives",
                                                        color = PocketTheme.colors.PhosphorDim,
                                                        fontFamily = PocketTheme.fontFamily,
                                                        fontSize = 9.sp,
                                                        maxLines = 2
                                                    )
                                                }
                                            }
                                            SavedDriveLines(bookmark, slots, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .focusRow(bar)
                    .onKeyEvent { event ->
                        // ▲ from the buttons: back to the save the controller was on, not whichever sits nearest.
                        event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp &&
                            (list.restore() || listEntry.requestFocus())
                    },
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selecting) {
                    Box(Modifier.weight(1f)) {
                        BookmarkAction("PICK…", shown.isNotEmpty(), { pickMenuOpen = true }, Modifier.fillMaxWidth(), row = bar)
                        SaveStatePickMenu(
                            expanded = pickMenuOpen,
                            onPick = { rule ->
                                pickMenuOpen = false
                                val picked = SaveStateSelection.picked(rule, shown, System.currentTimeMillis())
                                selection = picked
                                if (picked.ticked.isEmpty()) context.toast("No save states match")
                            },
                            onDismiss = { pickMenuOpen = false }
                        )
                    }
                    BookmarkAction(
                        if (selection.allTicked(shown)) "NONE" else "ALL",
                        SaveStateSelection.everySave(shown).isNotEmpty(),
                        { selection = selection.allOrNone(shown) },
                        Modifier.weight(1f),
                        row = bar
                    )
                    BookmarkAction("DELETE (${ticked.size})", ticked.isNotEmpty(), {
                        confirmingBulk = true
                    }, Modifier.weight(1f), row = bar)
                    BookmarkAction("DONE", true, { endSelect() }, Modifier.weight(1f), row = bar)
                } else {
                    BookmarkAction("RESUME", selectedBookmark != null, {
                        selectedBookmark?.let { onLaunch(it) }
                    }, Modifier.weight(1f), row = bar)
                    BookmarkAction(
                        "EXPORT FILES",
                        selectedBookmark != null && SaveStateDiskExporter.canExport(selectedBookmark),
                        { selectedBookmark?.let { onExportDisks(it) } },
                        // Its hint shows once a save that can be exported is picked.
                        Modifier.weight(1f).hintTarget(
                            HintTarget.SAVES_EXPORT,
                            enabled = selectedBookmark != null && SaveStateDiskExporter.canExport(selectedBookmark)
                        ),
                        row = bar
                    )
                    BookmarkAction("DELETE", selectedBookmark != null, {
                        pendingDelete = selectedBookmark
                    }, Modifier.weight(1f), row = bar)
                    // Its hint only once there are enough saves to want tidying.
                    BookmarkAction("SELECT", shown.isNotEmpty(), {
                        selection = SaveStateSelection.SELECTING
                    }, Modifier.weight(1f).hintTarget(HintTarget.SAVES_SELECT, enabled = bookmarks.size > SELECT_HINT_SAVES), row = bar)
                }
            }
        }
    }

    if (confirmingBulk) {
        DeleteStatesDialog(
            saves = ticked,
            sessionId = lastSessionId,
            onConfirm = {
                confirmingBulk = false
                onDeleteMany(ticked.mapTo(HashSet()) { it.id })
                endSelect()
            },
            onDismiss = { confirmingBulk = false }
        )
    }

    pendingDelete?.let { bookmark ->
        DeleteStateDialog(
            bookmark = bookmark,
            onConfirm = {
                pendingDelete = null
                selection = SaveStateSelection.NONE
                onDelete(bookmark)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
internal fun BookmarkThumbnail(
    thumbnailPath: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(thumbnailPath) {
        thumbnailPath?.let { path ->
            try { BitmapFactory.decodeFile(path) } catch (_: Exception) { null }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(PocketTheme.colors.DarkSurface)
            .border(1.dp, PocketTheme.colors.Border, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Save state screenshot",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                "NO\nPREVIEW",
                color = PocketTheme.colors.PhosphorDim,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
private fun DeleteStateDialog(
    bookmark: GameBookmark,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        title = "DELETE SAVE STATE?",
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                BookmarkThumbnail(
                    thumbnailPath = bookmark.thumbnailPath,
                    modifier = Modifier
                        .width(180.dp)
                        .aspectRatio(280f / 192f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "${bookmarkTimeLabel(bookmark)} · ${bookmark.gameDisplayName}",
                    color = PocketTheme.colors.PhosphorDim,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 10.sp
                )
            }
        },
        confirmLabel = "DELETE",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun BookmarkAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The row of buttons it's in, for a controller's ◀ ▶. */
    row: FocusRow
) {
    Box(
        modifier = modifier
            .rowItem(row)
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(
                if (enabled) PocketTheme.colors.PanelRaised else PocketTheme.colors.DarkSurface
            )
            .border(
                1.dp,
                if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.Divider,
                RoundedCornerShape(5.dp)
            )
            .then(
                if (enabled) Modifier.phosphorClickable(onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorDim,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * The date shown for a save state: when it was saved, which never changes
 * (the list is ordered by when each state was last played). States made
 * before save times were recorded show their last-played time instead,
 * labelled as such, so the label is never wrong.
 */
private fun bookmarkTimeLabel(bookmark: GameBookmark): String {
    val saved = bookmark.createdAt
    val (prefix, time) = if (saved != null) "Saved" to saved else "Played" to bookmark.lastPlayed
    val text = formatBookmarkTime(time)
    return "$prefix ${if (text == "Just now") "just now" else text}"
}

private fun formatBookmarkTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3600_000L -> "${diff / 60_000L}m ago"
        diff < 86400_000L -> "${diff / 3600_000L}h ago"
        diff < 604800_000L -> "${diff / 86400_000L}d ago"
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))
    }
}

/** SELECT's hint shows once there are more saves than this. */
private const val SELECT_HINT_SAVES = 10
