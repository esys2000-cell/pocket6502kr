@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.landing
import com.rainbowdev.pocket.design.components.LocalFocusNet
import com.rainbowdev.pocket.media.DiskPlace
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.NoticeDialog
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.focusStop
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.media.DiskDocument
import com.rainbowdev.pocket.media.DriveContents
import com.rainbowdev.pocket.media.holds

/**
 * The folder being browsed as the plain list shows it: its [subfolders]
 * and disk [files], the way back, and what a tapped row does.
 */
class DiskFileList(
    /** The folder listed (its rows are its): null before one is. */
    val place: DiskPlace?,
    val subfolders: List<DiskDocument>,
    /** Every file of the folder; those no machine in the app plays ([playable] false) show muted. */
    val files: List<DiskDocument>,
    val playable: (DiskDocument) -> Boolean,
    val canGoBack: Boolean,
    /** A disk tapped: into the target drive, or to whatever it's being chosen for. */
    val onOpenFile: (DiskDocument) -> Unit,
    val onOpenFolder: (DiskDocument) -> Unit,
    val onBack: () -> Unit,
    /** RENAME and DELETE; null: rows can't be selected. */
    val editing: ListEditing?
)

/**
 * RENAME and DELETE in the plain list: a long press selects a row, and taps
 * then select or drop rows. RENAME takes one folder (a file's name is how
 * the catalog and the library's edits know its disk); DELETE takes any,
 * after asking. [selected]: the selected rows' document ids; [busy]: one is
 * under way; [problem]: what the last one couldn't do.
 */
class ListEditing(
    val selected: Set<String>,
    val busy: Boolean,
    val problem: String?,
    val onToggle: (DiskDocument) -> Unit,
    val onClear: () -> Unit,
    val onProblemSeen: () -> Unit,
    val onRename: (folder: DiskDocument, name: String) -> Unit,
    val onDelete: (List<DiskDocument>) -> Unit
)

/**
 * The plain list of [list], beside the drive panel. While [downloading]
 * (the online library is open) its disks can't be opened or selected.
 * [onShowGrid]: GRID, back to the game grid; null when there's none.
 */
@Composable
internal fun DiskFileListPane(
    list: DiskFileList,
    hasDiskFolder: Boolean,
    /** The machine's drives: a disk in one is marked. */
    drives: List<DriveContents>,
    downloading: Boolean,
    onShowGrid: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier
) {
    val colors = PocketTheme.colors
    val listState = rememberLazyListState()
    // A controller moving between folders: the row it pressed went with the folder it was in, so it
    // lands where FolderLanding says, once the new folder is listed: down, its first entry; up, the
    // folder it came out of ("..", B or anything else that went up).
    val inputMode = LocalInputModeManager.current.inputMode
    val net = LocalFocusNet.current
    val backRow = remember { FocusRequester() }
    val rowFocus = remember { mutableMapOf<String, FocusRequester>() }
    fun rowFocus(key: String) = rowFocus.getOrPut(key) { FocusRequester() }
    var listedPath by remember { mutableStateOf(list.place?.path) }
    LaunchedEffect(list.place) {
        val from = listedPath
        val to = list.place?.path
        listedPath = to
        val landing = if (from != null && to != null) FolderLanding.between(from, to) else null
        if (landing == null || inputMode != InputMode.Keyboard) return@LaunchedEffect
        val keys = list.subfolders.map { folderKey(it) } + list.files.map { fileKey(it) }
        val pick = landing.pick(keys)
        // Announced to the screen's safety net (FocusNet), which waits for it.
        net.landing {
            withFrameNanos { }
            // Its row in the list: the way back is the first.
            val index = (pick ?: -1) + if (list.canGoBack) 1 else 0
            if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
            if (pick == null || !rowFocus(keys[pick]).requestFocus()) backRow.requestFocus()
        }
    }
    // Every type badge is as wide as a three-letter one, so names line up
    // whether the file is .DSK or .DO / .PO / .GZ.
    val badgeStyle = TextStyle(
        fontSize = 9.sp,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold
    )
    val badgeTextMeasurer = rememberTextMeasurer()
    val badgeWidth = with(LocalDensity.current) {
        badgeTextMeasurer.measure("WWW", badgeStyle).size.width.toDp()
    }
    val topBar = remember { FocusRow() }
    Column(modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        val totalCount = list.files.size + list.subfolders.size
        val editing = list.editing?.takeIf { !downloading }
        val selection = editing?.takeIf { it.selected.isNotEmpty() }
        // HOLD TO SELECT frames the whole list while there's a folder or file to hold and nothing's selected.
        val canHold = editing != null && selection == null && totalCount > 0
        editing?.problem?.let { NoticeDialog(title = "PROBLEM", message = it, onDismiss = editing.onProblemSeen) }
        if (selection != null) SelectionBar(selection, list.subfolders + list.files)
        else Row(
            modifier = Modifier
                .focusRow(topBar)
                .fillMaxWidth()
                .height(32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (list.canGoBack) "← .. / LOCAL ($totalCount)" else "LOCAL ($totalCount)",
                color = colors.PhosphorBright,
                fontSize = 10.sp,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            // A controller: ▲ lands on the bar's first button, ◀ ▶ walk it (FocusRow).
            val showGrid = onShowGrid?.takeIf { !downloading }
            if (showGrid != null) {
                SmallButton("▦ GRID", modifier = Modifier.rowItem(topBar), onClick = showGrid)
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (!downloading) {
                CloseButton(modifier = Modifier.rowItem(topBar), onClick = onDismiss)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (hasDiskFolder && (list.files.isNotEmpty() || list.subfolders.isNotEmpty() || list.canGoBack)) {
            Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 24.dp)
                        .hintTarget(HintTarget.LIST_ROWS, enabled = canHold),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (list.canGoBack) {
                        item { BackRow(list.onBack, Modifier.focusRequester(backRow)) }
                    }
                    items(list.subfolders.size) { index ->
                        val folder = list.subfolders[index]
                        val isSelected = selection != null && folder.documentId in selection.selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) colors.ActiveFill else colors.Panel)
                                .focusRequester(rowFocus(folderKey(folder)))
                                .listRowClicks(editing, isSelected, folder) { list.onOpenFolder(folder) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📁", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = folder.name,
                                color = colors.PhosphorMuted,
                                fontSize = 13.sp,
                                fontFamily = PocketTheme.fontFamily,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .basicMarquee()
                            )
                            if (isSelected) SelectedMark()
                        }
                    }
                    items(list.files.size) { index ->
                        val doc = list.files[index]
                        val isCurrent = !downloading && drives.holds(doc.name)
                        val isSelected = selection != null && doc.documentId in selection.selected
                        val playable = list.playable(doc)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isCurrent || isSelected) colors.ActiveFill else colors.Panel)
                                .focusRequester(rowFocus(fileKey(doc)))
                                .listRowClicks(editing, isSelected, doc, enabled = !downloading) { list.onOpenFile(doc) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TypeBadge(doc.extension, badgeStyle, badgeWidth, muted = !playable)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = doc.name.substringBeforeLast('.'),
                                color = when {
                                    !playable -> colors.PhosphorMuted
                                    isCurrent -> colors.Phosphor
                                    else -> colors.PhosphorBright
                                },
                                fontSize = 13.sp,
                                fontFamily = PocketTheme.fontFamily,
                                maxLines = 1,
                                modifier = Modifier
                                    .weight(1f)
                                    .basicMarquee()
                            )
                            if (isSelected) SelectedMark()
                        }
                    }
                }
                FastScrollThumb(
                    state = listState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        } else if (hasDiskFolder) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("This folder is empty", color = colors.PhosphorMuted, fontSize = 13.sp, fontFamily = PocketTheme.fontFamily)
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No games yet", color = colors.PhosphorMuted, fontSize = 14.sp, fontFamily = PocketTheme.fontFamily)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Set a folder to get started", color = colors.PhosphorMuted, fontSize = 11.sp, fontFamily = PocketTheme.fontFamily)
                }
            }
        }
    }
}

/**
 * A list row's taps: [onOpen] (into the folder, the disk into the drive),
 * or while rows are selected, selecting or dropping it. A long press does
 * that too. Without [editing], only [onOpen]. Not [enabled] (a file while
 * the online pane is up), it's still a stop for a controller's d-pad, to
 * read: else ▼ stopped at the last folder, every file out of reach.
 */
private fun Modifier.listRowClicks(
    editing: ListEditing?,
    isSelected: Boolean,
    entry: DiskDocument,
    enabled: Boolean = true,
    onOpen: () -> Unit
): Modifier = semantics { selected = isSelected }.then(
    if (!enabled) Modifier.focusStop()
    else Modifier.phosphorClickable(
        onLongClick = editing?.let { { it.onToggle(entry) } },
        onLongClickLabel = editing?.let { if (isSelected) "Deselect" else "Select" }
    ) {
        if (editing != null && editing.selected.isNotEmpty()) editing.onToggle(entry) else onOpen()
    }
)

@Composable
private fun SelectedMark() {
    Spacer(modifier = Modifier.width(8.dp))
    Text("✓", color = PocketTheme.colors.Phosphor, fontSize = 14.sp, fontFamily = PocketTheme.fontFamily, fontWeight = FontWeight.Bold)
}

/**
 * The list's top bar while rows are selected: how many, RENAME (one
 * folder), DELETE and CANCEL, and their dialogs. [entries]: the rows shown.
 */
@Composable
private fun SelectionBar(editing: ListEditing, entries: List<DiskDocument>) {
    val chosen = entries.filter { it.documentId in editing.selected }
    val renamable = chosen.singleOrNull()?.takeIf { it.isDirectory && it.canRename }
    val deletable = chosen.isNotEmpty() && chosen.all { it.canDelete }
    var renaming by remember { mutableStateOf<DiskDocument?>(null) }
    var deleting by remember { mutableStateOf<List<DiskDocument>?>(null) }
    SelectionBar(
        count = chosen.size,
        hint = HintTarget.LIST_SELECTION_BAR,
        busy = editing.busy,
        canDelete = deletable,
        onDelete = { deleting = chosen },
        onCancel = editing.onClear
    ) { row ->
        if (renamable != null) {
            SmallButton("RENAME", enabled = !editing.busy, modifier = Modifier.rowItem(row)) { renaming = renamable }
            Spacer(modifier = Modifier.width(6.dp))
        }
    }
    renaming?.let { folder ->
        val others = entries.filter { it.documentId != folder.documentId }.map { it.name }
        FolderRenameDialog(folder.name, problemOf = { FolderName.problem(it, others) }) { name ->
            renaming = null
            if (name != null) editing.onRename(folder, name)
        }
    }
    deleting?.let { items ->
        ConfirmDialog(
            title = DiskFolderEditor.deleteQuestion(items),
            message = "This can't be undone.",
            confirmLabel = "DELETE",
            onConfirm = {
                deleting = null
                editing.onDelete(items)
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun BackRow(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PocketTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(colors.PanelRaised)
            .phosphorClickable(onClick = onBack)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("←", color = colors.PhosphorDim, fontSize = 14.sp, fontFamily = PocketTheme.fontFamily, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(10.dp))
        Text("..", color = colors.PhosphorDim, fontSize = 13.sp, fontFamily = PocketTheme.fontFamily)
    }
}

/** A file row's type badge, in [style], [width] wide; [muted] for a file no machine in the app plays. */
@Composable
private fun TypeBadge(extension: String, style: TextStyle, width: Dp, muted: Boolean = false) {
    val colors = PocketTheme.colors
    Text(
        text = extension.uppercase(),
        color = if (muted) colors.PhosphorMuted else when (extension) {
            "hdv" -> colors.DiskHdv
            "woz" -> colors.DiskWoz
            "2mg", "2img" -> colors.Disk2mg
            "nib" -> colors.DiskNib
            "zip", "gz" -> colors.DiskZip
            else -> colors.DiskOther
        },
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier
            .background(colors.DarkSurface, RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .width(width)
    )
}

/** A folder's row and a file's, as a controller's landing knows them ([FolderLanding]). */
private fun folderKey(folder: DiskDocument) = "folder ${folder.name}"
private fun fileKey(file: DiskDocument) = "file ${file.name}"
