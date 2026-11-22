package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.design.components.DialogFrame
import com.rainbowdev.pocket.design.components.DialogItem
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * PROGRAMS ON DISK (DISK_BROWSER_DESIGN.md section 5), full screen: two panes,
 * the disk's files on the left and the card's programs on the right; tap to
 * move a file across, ✕ to remove a program (a disk file shows on the left
 * again). The right pane always works, even when the disk can't be read.
 * Nothing is decided from the files. The list's rules are in [ProgramsEditor].
 */
@Composable
fun ProgramsOnDiskScreen(game: LibraryGame, library: GameLibrary, onDone: () -> Unit) {
    // The game's own machine's readers: no other machine's disk system is asked or named.
    val readers = library.programs.of(game.group)
    var editor by remember { mutableStateOf(ProgramsEditor.open(game.contains, library.starts(game))) }
    var read by remember { mutableStateOf(DisksRead(DiskFiles.Reading, emptyList())) }
    var adding by remember { mutableStateOf("") }
    // The program whose file is being picked (its index), or null.
    var linking by remember { mutableStateOf<Int?>(null) }
    // Typing in a name box: a tap on an empty part of the screen, the
    // keyboard's Done or opening the file list ends it (hides the keyboard).
    val focus = LocalFocusManager.current

    LaunchedEffect(game.id) {
        read = withContext(Dispatchers.IO) {
            val disks = game.presentDisks.map { it.fileName }
            DisksRead.from(disks, disks.mapNotNull { disk -> library.readFiles(game, disk)?.let { disk to it } }.toMap(), readers)
        }
    }

    BackHandler(onBack = onDone)
    // Full screen, like the app's other screens (About, ROM setup); it slides
    // down from the top (SlideOverlay, in DiskBrowserContent).
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketTheme.colors.Background)
            // Taps on the empty parts don't reach the browser underneath; they
            // also end typing in a name box.
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { focus.clearFocus() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Programs on this disk", color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily,
                fontSize = 13.sp)
            // Two panes, like a file manager: the disk's files on the left, the
            // card's programs on the right. Each scrolls on its own.
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DiskPane(read.files, editor.notOnCard(read.files, read.startable), full = editor.full, many = game.presentDisks.size > 1,
                    onAdd = { editor = editor.addFromDisk(it, read.files) }, modifier = Modifier.weight(1f).fillMaxHeight())
                CardPane(
                    editor, showLinks = read.startable.isNotEmpty(), startable = read.startable, programs = readers,
                    adding = adding, onAdding = { adding = it },
                    onChange = { editor = it }, onLink = { focus.clearFocus(); linking = it },
                    modifier = Modifier.weight(1.25f).fillMaxHeight()
                )
            }
            val notOnCard = editor.notOnCard(read.files, read.startable)
            // One row: ADD ALL FROM DISK at the left, under the disk pane;
            // SAVE and CANCEL at the right, well away from it.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (notOnCard.isNotEmpty()) {
                    SmallButton("ADD ALL FROM DISK", enabled = !editor.full) {
                        editor = notOnCard.fold(editor) { e, n -> e.addFromDisk(n, read.files) }
                    }
                }
                Spacer(Modifier.weight(1f))
                // Its hint once something's changed: nothing is kept without it.
                SmallButton("SAVE", hint = HintTarget.PROGRAMS_SAVE.takeIf { editor.changed }) {
                    if (editor.changed) {
                        val saved = editor.toSave(library.catalogPrograms(game))
                        library.setPrograms(game, saved.programs, saved.files)
                    }
                    onDone()
                }
                SmallButton("CANCEL") { onDone() }
            }
        }
    }

    linking?.let { i ->
        val row = editor.rows.getOrNull(i)
        if (row == null) { linking = null; return@let }
        val current = when (val l = editor.linkOf(i, read.startable)) {
            is StartPrograms.Link.Saved -> l.file
            is StartPrograms.Link.ByName -> l.file
            else -> null
        }
        LinkFileDialog(row.name.trim(), StartPrograms.pickerOrder(row.name, read.startable), current, readers,
            many = read.startable.map { it.disk }.distinct().size > 1,
            onPick = { file -> editor = editor.link(i, file); linking = null },
            onDismiss = { linking = null })
    }
}

/** The right pane: the card's programs, numbered, each with its file icon; then Add a program. */
@Composable
private fun CardPane(
    editor: ProgramsEditor,
    showLinks: Boolean,
    startable: List<StartFile>,
    programs: ProgramReaders,
    adding: String,
    onAdding: (String) -> Unit,
    onChange: (ProgramsEditor) -> Unit,
    onLink: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PocketTheme.colors
    Column(
        modifier = modifier
            .drawBehind {
                drawLine(colors.Divider, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 1.dp.toPx())
            }
            .padding(start = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PaneHeader("ON THE CARD (${editor.rows.size})")
        // The icons only show when the disk has files START A PROGRAM could start.
        if (showLinks && editor.rows.isNotEmpty()) FileLinkKey()
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (editor.rows.isEmpty()) {
                Text("No programs listed, so the card shows as one title.", color = colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily, fontSize = 11.sp)
            }
            // The file icons' hint points at the first that isn't ✓.
            val firstToFix = if (!showLinks) -1 else editor.rows.indices.firstOrNull { i ->
                editor.linkOf(i, startable)?.let { FileLinkState.of(it) != FileLinkState.LINKED } == true
            } ?: -1
            // The "tap an icon" hint: the first program that has an icon at all.
            val firstWithIcon = if (!showLinks) -1 else editor.rows.indices.firstOrNull { i ->
                editor.linkOf(i, startable) != null
            } ?: -1
            editor.rows.forEachIndexed { i, row ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${i + 1}", color = colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily,
                        fontSize = 11.sp, modifier = Modifier.width(20.dp))
                    // Its file for START A PROGRAM: only when the disk has files it could start.
                    if (showLinks) {
                        editor.linkOf(i, startable)?.let { link ->
                            Box(
                                Modifier
                                    .hintTarget(HintTarget.PROGRAMS_FILE_ICON, enabled = i == firstToFix)
                                    .hintTarget(HintTarget.PROGRAMS_FIRST_ICON, enabled = i == firstWithIcon)
                            ) {
                                FileLinkButton(link, row.name, programs) { onLink(i) }
                            }
                        }
                    }
                    TextBox(row.name, modifier = Modifier.weight(1f)) { onChange(editor.rename(i, it)) }
                    SmallButton("▲", enabled = i > 0) { onChange(editor.move(i, i - 1)) }
                    SmallButton("▼", enabled = i < editor.rows.lastIndex) { onChange(editor.move(i, i + 1)) }
                    SmallButton("✕") { onChange(editor.remove(i)) }
                }
            }
        }
        if (editor.full) Hint("${ProgramsEditor.MAX_PROGRAMS} programs is the most a disk can list.")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextBox(adding, placeholder = "Add a program…", modifier = Modifier.weight(1f), onChange = onAdding)
            SmallButton("ADD", enabled = adding.isNotBlank() && !editor.full) {
                onChange(editor.add(adding)); onAdding("")
            }
        }
    }
}

/**
 * Which file starts [program]: the card's startable files, closest names first.
 * Only files: a wrong link is fixed by picking the right one, and a program is
 * kept out of START A PROGRAM by removing it (decided 2026-10-26).
 */
@Composable
private fun LinkFileDialog(
    program: String,
    files: List<StartFile>,
    current: StartFile?,
    programs: ProgramReaders,
    many: Boolean,
    onPick: (StartFile) -> Unit,
    onDismiss: () -> Unit
) {
    DialogFrame("Start \"$program\" from which file?", onDismiss = onDismiss) {
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // The hint points at the ● file, or the first when none is picked yet.
            val hintAt = files.indexOfFirst { f ->
                current != null && f.disk.equals(current.disk, ignoreCase = true) && f.file == current.file
            }.coerceAtLeast(0)
            items(files.size) { i ->
                val f = files[i]
                val picked = current != null && f.disk.equals(current.disk, ignoreCase = true) && f.file == current.file
                Box(Modifier.hintTarget(HintTarget.DIALOG_START_FILE, enabled = i == hintAt)) {
                DialogItem(
                    (if (picked) "● " else "○ ") + f.file,
                    sub = programs.typeLabel(f) + (if (many) " · ${f.disk}" else ""),
                    color = if (picked) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor
                ) { onPick(f) }
                }
            }
        }
    }
}

/** The left pane: what the disk's directory lists, minus what's on the card ([left]). Tap to move right. */
@Composable
private fun DiskPane(
    files: DiskFiles,
    left: List<String>,
    full: Boolean,
    many: Boolean,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PaneHeader(
            when (files) {
                is DiskFiles.Listed -> "ON THE DISK (${files.names.size})"
                else -> "ON THE DISK"
            }
        )
        val message = when {
            files == DiskFiles.Reading -> "Reading the disk…"
            files is DiskFiles.NotRead -> (files.reads?.let { "The app can only list the programs on $it disks, and this game isn't on one." }
                ?: "The app can't list the programs on this machine's disks yet.") + "\n\nType the programs on the right."
            files is DiskFiles.Unreadable -> (if (many) "Can't read these disks" else "Can't read this disk") +
                " (copy-protected, too large, or not ${files.formats}).\n\nType the programs on the right."
            files == DiskFiles.NothingToStart ->
                (if (many) "Nothing on these disks" else "Nothing on this disk") + " starts by itself: ▶ BOOT starts the game."
            left.isEmpty() -> "Everything the disk lists is on the card."
            else -> null
        }
        if (message != null) {
            Text(message, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily,
                fontSize = 11.sp, lineHeight = 14.sp)
        } else {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                left.forEachIndexed { index, n ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .hintTarget(HintTarget.PROGRAMS_DISK_ROW, enabled = index == 0 && !full)
                            .clip(RoundedCornerShape(5.dp))
                            .background(PocketTheme.colors.Panel)
                            .phosphorClickable(enabled = !full) { onAdd(n) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // One line that scrolls sideways (swipe) when it's longer than the pane;
                        // a tap still moves it across.
                        Text(n, color = if (full) PocketTheme.colors.PhosphorDim else PocketTheme.colors.Phosphor,
                            fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, maxLines = 1, softWrap = false,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()))
                        Text("▶", color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily, fontSize = 11.sp, modifier = modifier)
}

@Composable
private fun Hint(text: String) {
    Text(text, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
        modifier = Modifier.padding(top = 4.dp))
}

/** A one-line text box like RENAME's, at most [ProgramsEditor.MAX_NAME_LENGTH] characters. */
@Composable
private fun TextBox(value: String, modifier: Modifier = Modifier, placeholder: String? = null, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (value.isEmpty() && placeholder != null) {
            Text(placeholder, color = PocketTheme.colors.PhosphorDim, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(ProgramsEditor.MAX_NAME_LENGTH)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            textStyle = TextStyle(color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp),
            cursorBrush = SolidColor(PocketTheme.colors.Phosphor),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
