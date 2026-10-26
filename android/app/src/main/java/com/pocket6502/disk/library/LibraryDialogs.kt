package com.pocket6502.disk.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pocket6502.core.AutoStart
import com.pocket6502.ui.components.rememberUniqueKeys
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

@Composable
private fun DialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Pocket6502Colors.PanelRaised)
                .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // At most 2 lines: a long title name mustn't push the buttons off a landscape screen.
            Text(title, color = Pocket6502Colors.PhosphorBright, fontFamily = Pocket6502FontFamily, fontSize = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
            content()
        }
    }
}

@Composable
private fun DialogItem(label: String, sub: String? = null, color: androidx.compose.ui.graphics.Color = Pocket6502Colors.Phosphor, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(Pocket6502Colors.Panel)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, color = color, fontFamily = Pocket6502FontFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 9.sp, maxLines = 1)
    }
}

/** A question with a few answers; [onChoice] gets the index, or the last index on dismiss. */
@Composable
fun ChoiceDialog(title: String, choices: List<String>, onChoice: (Int) -> Unit) {
    DialogFrame(title, onDismiss = { onChoice(choices.lastIndex) }) {
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(choices.size) { i ->
                DialogItem(choices[i], color = if (i == choices.lastIndex && choices[i] == "CANCEL") Pocket6502Colors.PhosphorMuted else Pocket6502Colors.Phosphor) {
                    onChoice(i)
                }
            }
        }
    }
}

/** Longest name you can type for a title; 99% of catalog titles fit. */
internal const val MAX_TITLE_LENGTH = LibraryEdits.MAX_TITLE_CHARS

/**
 * START A PROGRAM (DISK_BROWSER_DESIGN.md, "START A TITLE DIRECTLY"): one row
 * per title that can be started, its name, file and type, and START. START
 * boots the disk and starts that title, skipping the disk's menu.
 */
@Composable
fun StartTitleDialog(
    rows: List<StartTitles.Row>,
    unlinked: List<String> = emptyList(),
    onStart: (StartTitles.Row) -> Unit,
    /** TITLES ON DISK, shown with the amber line: closes this and opens the card's titles. */
    onOpenTitles: () -> Unit,
    onDismiss: () -> Unit
) {
    DialogFrame("Start which program?", onDismiss = onDismiss) {
        // The list takes only the room the notes and CANCEL leave, and scrolls.
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(rows.size) { i ->
                val row = rows[i]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Pocket6502Colors.Panel)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.title, color = Pocket6502Colors.PhosphorBright, fontFamily = Pocket6502FontFamily,
                            fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(row.detail, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily,
                            fontSize = 9.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    SmallButton("▶ START") { onStart(row) }
                }
            }
        }
        Text("Skips the disk's menu. A program that needs the menu to set things up first may not run: use BOOT for it.",
            color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        if (rows.any { !AutoStart.startsDirectly(it.start.type) }) {
            Text("Integer BASIC programs need Integer BASIC loaded first, and this Apple doesn't have it built in. BOOT works only if the disk's own menu loads it.",
                color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        }
        // Where to fix the titles that aren't here; fixing happens only in TITLES ON DISK,
        // which marks each one. A count only, however long the names are; wraps to a
        // second line so "PROGRAMS ON DISK" is never cut off.
        if (unlinked.isNotEmpty()) {
            val text = if (unlinked.size == 1) "1 program has no file. Link it in PROGRAMS ON DISK."
                else "${unlinked.size} programs have no file. Link them in PROGRAMS ON DISK."
            Text(text, color = Pocket6502Colors.Amber, fontFamily = Pocket6502FontFamily, fontSize = 10.sp,
                lineHeight = 13.sp, maxLines = 2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("CANCEL", onClick = onDismiss)
            // Wherever the amber line is, the way to fix it is one tap away.
            if (unlinked.isNotEmpty()) SmallButton("PROGRAMS ON DISK", onClick = onOpenTitles)
        }
    }
}

/**
 * RENAME: the name shown for this title. ORIGINAL NAME brings back the
 * catalog's / file's name; SAVE needs some text. Typing and pasting stop at
 * [MAX_TITLE_LENGTH]; a longer catalog name already in the box can still be
 * shortened, just not lengthened.
 */
@Composable
fun RenameDialog(current: String, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(current) }
    DialogFrame("Name shown for this title (your files aren't changed)", onDismiss = { onDone(null) }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(5.dp))
                .border(1.dp, Pocket6502Colors.PhosphorMuted, RoundedCornerShape(5.dp))
                .padding(8.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { new ->
                    text = if (new.length <= MAX_TITLE_LENGTH || new.length < text.length) new
                    else new.take(maxOf(MAX_TITLE_LENGTH, text.length))
                },
                singleLine = true,
                textStyle = TextStyle(color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, fontSize = 13.sp),
                cursorBrush = SolidColor(Pocket6502Colors.Phosphor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallButton("SAVE", enabled = text.isNotBlank()) { onDone(if (text == current) null else text) }
            SmallButton("ORIGINAL NAME") { onDone("") }
            SmallButton("CANCEL") { onDone(null) }
        }
    }
}

/**
 * MOVE TO TITLE… (DISK_BROWSER_DESIGN.md section 4): pick a title in this
 * folder or New title; for a catalog title, then AS WHICH DISK?.
 */
@Composable
fun MoveToGameDialog(disk: LibraryDisk, from: LibraryGame, library: GameLibrary, onDone: () -> Unit) {
    var target by remember { mutableStateOf<LibraryGame?>(null) }
    val picked = target
    if (picked == null) {
        val others = library.games.filter { it.id != from.id }
        // New title on a disk that's already alone on its card only swaps a
        // catalog card for a plain one (losing its title and N TITLES tag).
        val alone = from.presentDisks.size <= 1
        val moved = library.isMoved(disk.fileName)
        DialogFrame("Move ${disk.fileName} to which title?", onDismiss = onDone) {
            val otherKeys = rememberUniqueKeys(others, what = "card", prefix = "game:") { it.id }
            LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (moved) {
                    item {
                        DialogItem("Put back", sub = "Undo the move: back where the catalog puts it", color = Pocket6502Colors.Amber) {
                            library.putBack(disk.fileName)
                            onDone()
                        }
                    }
                }
                if (!alone) {
                    item {
                        DialogItem("New title", sub = "Make this disk a card of its own", color = Pocket6502Colors.Amber) {
                            library.move(disk.fileName, from, null)
                            onDone()
                        }
                    }
                }
                items(others.size, key = { otherKeys[it] }) { index ->
                    val game = others[index]
                    DialogItem(game.fullTitle, sub = if (game.presentDisks.size == 1) "1 disk" else "${game.presentDisks.size} disks") {
                        if (game.missingDisks.isNotEmpty()) target = game
                        else { library.move(disk.fileName, from, game); onDone() }
                    }
                }
            }
        }
    } else {
        DialogFrame("As which disk of ${picked.title}?", onDismiss = onDone) {
            // The missing disks scroll in the room left; "Just add it" stays on screen below.
            LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(picked.missingDisks) { missing ->
                    DialogItem(missing.label ?: missing.fileName, sub = if (missing.boot) "boot disk" else null) {
                        library.move(disk.fileName, from, picked, missing.fileName)
                        onDone()
                    }
                }
            }
            DialogItem("Just add it", sub = "Keep its own name", color = Pocket6502Colors.PhosphorMuted) {
                library.move(disk.fileName, from, picked)
                onDone()
            }
        }
    }
}

/** What the disk's directory gave: still reading, its suggestions, or none readable. */
private sealed interface DiskFiles {
    data object Reading : DiskFiles
    /** [names] the cleaned suggestions; [sources] which file each came from, when it can be started. */
    data class Listed(val names: List<String>, val sources: Map<String, StartFile> = emptyMap()) : DiskFiles
    data object Unreadable : DiskFiles
}

private const val MAX_TITLES = LibraryEdits.MAX_TITLES

/**
 * TITLES ON DISK (DISK_BROWSER_DESIGN.md section 5), full screen: two panes, the disk's
 * files on the left and the card's titles on the right; tap to move a file
 * across, ✕ to remove a title (a disk file shows on the left again). The right pane always works, even when the
 * disk can't be read. Nothing is decided from the files.
 */
@Composable
fun TitlesOnDiskScreen(game: LibraryGame, library: GameLibrary, onDone: () -> Unit) {
    val start = remember { game.contains }
    val titles = remember { mutableStateListOf<String>().apply { addAll(start.map { it.take(MAX_TITLE_LENGTH) }.take(MAX_TITLES)) } }
    // START A TITLE…: the file behind each title, kept in step with [titles]
    // (null for a typed one). Moving, editing and removing a title carry it.
    val startsAtOpen = remember { library.starts(game) }
    val origins = remember { mutableStateListOf<StartFile?>().apply { addAll(titles.map { startsAtOpen[it] }) } }
    var adding by remember { mutableStateOf("") }
    var files by remember { mutableStateOf<DiskFiles>(DiskFiles.Reading) }
    // Every file START A TITLE… could start, for the line under each title and its picker.
    var startable by remember { mutableStateOf<List<StartFile>>(emptyList()) }
    // The title whose file is being picked (its index), or null.
    var linking by remember { mutableStateOf<Int?>(null) }

    // Suggestions from every disk of the card that can be read (a two-sided
    // compilation has games on both sides); the user's list is the answer.
    LaunchedEffect(game.id) {
        files = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val read = game.presentDisks.filter { DiskDirectory.canRead(it.fileName) }.flatMap { disk ->
                library.readDirectory(disk.fileName).orEmpty().map { disk.fileName to it }
            }
            startable = StartTitles.startable(read.groupBy({ it.first }, { it.second }))
            val suggested = DiskDirectory.suggestionsFrom(read.map { it.second.name })
            // A DOS 3.3 file of a type DOS can start: remember it for START A TITLE….
            val byName = read.associateBy({ it.second.name }, { it })
            val sources = suggested.mapNotNull { (title, file) ->
                val (disk, entry) = byName[file] ?: return@mapNotNull null
                if (!entry.dos33 || !com.pocket6502.core.AutoStart.canStart(entry.type)) return@mapNotNull null
                title to StartFile(disk.lowercase(), entry.name, entry.type!!)
            }.toMap()
            suggested.map { it.first }.takeIf { it.isNotEmpty() }
                ?.let { DiskFiles.Listed(it, sources) } ?: DiskFiles.Unreadable
        }
    }

    fun add(text: String, origin: StartFile? = null) {
        val t = text.trim().take(MAX_TITLE_LENGTH)
        if (t.isNotEmpty() && titles.size < MAX_TITLES && titles.none { it.equals(t, ignoreCase = true) }) {
            titles += t
            origins += origin
        }
    }
    /** A file from the disk pane: its file comes along. */
    fun addFromDisk(name: String) = add(name, (files as? DiskFiles.Listed)?.sources?.get(name))
    fun swap(i: Int, j: Int) {
        titles.add(j, titles.removeAt(i))
        origins.add(j, origins.removeAt(i))
    }

    androidx.activity.compose.BackHandler(onBack = onDone)
    // Full screen, like the app's other screens (About, ROM setup); it slides
    // down from the top (SlideOverlay, in DiskBrowserContent).
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Pocket6502Colors.Background)
            // Taps on the empty parts don't reach the browser underneath.
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            ) { }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Programs on this disk", color = Pocket6502Colors.PhosphorBright, fontFamily = Pocket6502FontFamily,
                fontSize = 13.sp)
            // Two panes, like a file manager: the disk's files on the left, the
            // card's titles on the right. Each scrolls on its own.
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DiskPane(files, titles, full = titles.size >= MAX_TITLES, many = game.presentDisks.size > 1,
                    onAdd = ::addFromDisk, modifier = Modifier.weight(1f).fillMaxHeight())
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .drawBehind {
                            drawLine(Pocket6502Colors.Divider, androidx.compose.ui.geometry.Offset(0f, 0f),
                                androidx.compose.ui.geometry.Offset(0f, size.height), strokeWidth = 1.dp.toPx())
                        }
                        .padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaneHeader("ON THE CARD (${titles.size})")
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (titles.isEmpty()) {
                            Text("No programs listed: the card shows as one title.", color = Pocket6502Colors.PhosphorMuted,
                                fontFamily = Pocket6502FontFamily, fontSize = 11.sp)
                        }
                        titles.forEachIndexed { i, t ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${i + 1}", color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily,
                                    fontSize = 11.sp, modifier = Modifier.width(20.dp))
                                // Editing the text keeps its file (origins is by position).
                                TextBox(t, modifier = Modifier.weight(1f)) { titles[i] = it }
                                SmallButton("▲", enabled = i > 0) { swap(i, i - 1) }
                                SmallButton("▼", enabled = i < titles.lastIndex) { swap(i, i + 1) }
                                // Removes it; a disk file shows on the left again.
                                SmallButton("✕") { titles.removeAt(i); origins.removeAt(i) }
                            }
                            // Its file for START A TITLE…: only when the disk has files it could start.
                            if (startable.isNotEmpty()) {
                                LinkLine(StartTitles.link(t.trim(), origins.getOrNull(i), startable),
                                    modifier = Modifier.padding(start = 24.dp)) { linking = i }
                            }
                        }
                    }
                    if (titles.size >= MAX_TITLES) Hint("$MAX_TITLES programs is the most a disk can list.")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextBox(adding, placeholder = "Add a program…", modifier = Modifier.weight(1f)) { adding = it }
                        SmallButton("ADD", enabled = adding.isNotBlank() && titles.size < MAX_TITLES) { add(adding); adding = "" }
                    }
                }
            }
            val changed = titles.toList() != start || origins.toList() != start.map { startsAtOpen[it] }
            val notOnCard = filesNotOnCard(files, titles)
            // One row: ADD ALL FROM DISK at the left, under the disk pane;
            // SAVE and CANCEL at the right, well away from it.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (notOnCard.isNotEmpty()) {
                    SmallButton("ADD ALL FROM DISK", enabled = titles.size < MAX_TITLES) { notOnCard.forEach(::addFromDisk) }
                }
                Spacer(Modifier.weight(1f))
                SmallButton("SAVE") {
                    if (changed) {
                        val starts = titles.indices.mapNotNull { i ->
                            origins.getOrNull(i)?.let { titles[i].trim().take(MAX_TITLE_LENGTH) to it }
                        }.filter { it.first.isNotEmpty() }.toMap()
                        val list = titles.map { it.trim() }.filter { it.isNotEmpty() }
                        // The catalog's own list again: no need to keep it as an edit.
                        library.setTitles(game, if (list == library.catalogTitles(game)) null else list, starts)
                    }
                    onDone()
                }
                SmallButton("CANCEL") { onDone() }
            }
        }
    }

    linking?.let { i ->
        val title = titles.getOrNull(i)
        if (title == null) { linking = null; return@let }
        val current = when (val l = StartTitles.link(title.trim(), origins.getOrNull(i), startable)) {
            is StartTitles.Link.Saved -> l.file
            is StartTitles.Link.ByName -> l.file
            else -> null
        }
        LinkFileDialog(title.trim(), StartTitles.pickerOrder(title, startable), current,
            many = startable.map { it.disk }.distinct().size > 1,
            onPick = { file -> origins[i] = file; linking = null },
            onDismiss = { linking = null })
    }
}

/**
 * The line under a title in TITLES ON DISK: which file START A TITLE… starts
 * it from, and a tap to change it (DISK_BROWSER_DESIGN.md, "Linking a title to a file").
 */
@Composable
private fun LinkLine(link: StartTitles.Link, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (text, color) = when (link) {
        is StartTitles.Link.Saved -> "▸ ${link.file.file} · ${AutoStart.typeLabel(link.file.type)}" to Pocket6502Colors.Phosphor
        is StartTitles.Link.ByName -> "▸ ${link.file.file} · ${AutoStart.typeLabel(link.file.type)} (by name)" to Pocket6502Colors.Phosphor
        is StartTitles.Link.Several -> "▸ ${link.files.size} files match, tap to pick one" to Pocket6502Colors.Amber
        is StartTitles.Link.Gone -> "▸ ${link.file.file} is no longer on disk" to Pocket6502Colors.Amber
        StartTitles.Link.None -> "▸ Not linked to a file on disk" to Pocket6502Colors.PhosphorMuted
    }
    Text(text, color = color, fontFamily = Pocket6502FontFamily, fontSize = 10.sp, maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 3.dp))
}

/**
 * Which file starts [title]: the card's startable files, closest names first.
 * Only files: a wrong link is fixed by picking the right one, and a title is
 * kept out of START A TITLE… by removing it (decided 2026-10-26).
 */
@Composable
private fun LinkFileDialog(
    title: String,
    files: List<StartFile>,
    current: StartFile?,
    many: Boolean,
    onPick: (StartFile) -> Unit,
    onDismiss: () -> Unit
) {
    DialogFrame("Start \"$title\" from which file?", onDismiss = onDismiss) {
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(files.size) { i ->
                val f = files[i]
                val picked = current != null && f.disk.equals(current.disk, ignoreCase = true) && f.file == current.file
                DialogItem(
                    (if (picked) "● " else "○ ") + f.file,
                    sub = AutoStart.typeLabel(f.type) + (if (many) " · ${f.disk}" else ""),
                    color = if (picked) Pocket6502Colors.PhosphorBright else Pocket6502Colors.Phosphor
                ) { onPick(f) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("CANCEL", onClick = onDismiss)
        }
    }
}

/** The disk's file names that aren't on the card yet (case doesn't matter). */
private fun filesNotOnCard(files: DiskFiles, titles: List<String>): List<String> =
    (files as? DiskFiles.Listed)?.names.orEmpty().filter { n -> titles.none { it.equals(n, ignoreCase = true) } }

/** The left pane: what the disk's directory lists, minus what's on the card. Tap to move right. */
@Composable
private fun DiskPane(
    files: DiskFiles,
    titles: List<String>,
    full: Boolean,
    many: Boolean,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val left = filesNotOnCard(files, titles)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PaneHeader(
            when (files) {
                is DiskFiles.Listed -> "ON THE DISK (${files.names.size})"
                else -> "ON THE DISK"
            }
        )
        val message = when {
            files == DiskFiles.Reading -> "Reading the disk…"
            files == DiskFiles.Unreadable -> (if (many) "Can't read these disks" else "Can't read this disk") +
                " (a hard disk, copy-protected, or not DOS 3.3 / ProDOS).\n\nType the programs on the right."
            left.isEmpty() -> "Everything the disk lists is on the card."
            else -> null
        }
        if (message != null) {
            Text(message, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily,
                fontSize = 11.sp, lineHeight = 14.sp)
        } else {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                left.forEach { n ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(Pocket6502Colors.Panel)
                            .phosphorClickable(enabled = !full) { onAdd(n) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // One line that scrolls sideways (swipe) when it's longer than the pane;
                        // a tap still moves it across.
                        Text(n, color = if (full) Pocket6502Colors.PhosphorDim else Pocket6502Colors.Phosphor,
                            fontFamily = Pocket6502FontFamily, fontSize = 12.sp, maxLines = 1, softWrap = false,
                            modifier = Modifier.weight(1f).horizontalScroll(androidx.compose.foundation.rememberScrollState()))
                        Text("▶", color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Pocket6502Colors.PhosphorBright, fontFamily = Pocket6502FontFamily, fontSize = 11.sp, modifier = modifier)
}

@Composable
private fun Hint(text: String) {
    Text(text, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 10.sp,
        modifier = Modifier.padding(top = 4.dp))
}

/** A one-line text box like RENAME's, at most [MAX_TITLE_LENGTH] characters. */
@Composable
private fun TextBox(value: String, modifier: Modifier = Modifier, placeholder: String? = null, onChange: (String) -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, Pocket6502Colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (value.isEmpty() && placeholder != null) {
            Text(placeholder, color = Pocket6502Colors.PhosphorDim, fontFamily = Pocket6502FontFamily, fontSize = 12.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(MAX_TITLE_LENGTH)) },
            singleLine = true,
            textStyle = TextStyle(color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, fontSize = 12.sp),
            cursorBrush = SolidColor(Pocket6502Colors.Phosphor),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
