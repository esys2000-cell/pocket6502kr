package com.rainbowdev.pocket.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rainbowdev.pocket.design.components.rememberUniqueKeys
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PopupHintHost
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

@Composable
internal fun DialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss
    ) {
        // Popups are their own window: hints inside them are drawn here.
        PopupHintHost {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PocketTheme.colors.PanelRaised)
                .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Up to 4 lines, so a question such as BOOT's "…BOOT will start it
            // from now on." shows whole. The lists below take only the room
            // left (weight, fill = false) and scroll, so their last rows and the
            // buttons stay on a landscape screen; 4 still stops a file name of
            // hundreds of characters ("Move … to which title?") taking it all.
            Text(title, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp,
                maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
            content()
        }
        }
    }
}

@Composable
internal fun DialogItem(label: String, sub: String? = null, color: Color = PocketTheme.colors.Phosphor, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(PocketTheme.colors.Panel)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, color = color, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 9.sp, maxLines = 1)
    }
}

/**
 * A question with a few answers; [onChoice] gets the index, or the last
 * index on dismiss. [hintChoice]: the answer a hint points at (BOOT's ▶ disk).
 */
@Composable
fun ChoiceDialog(title: String, choices: List<String>, hintChoice: Int? = null, onChoice: (Int) -> Unit) {
    DialogFrame(title, onDismiss = { onChoice(choices.lastIndex) }) {
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(choices.size) { i ->
                Box(Modifier.hintTarget(HintTarget.DIALOG_LIKELY_DISK, enabled = i == hintChoice)) {
                    DialogItem(choices[i], color = if (i == choices.lastIndex && choices[i] == "CANCEL") PocketTheme.colors.PhosphorMuted else PocketTheme.colors.Phosphor) {
                        onChoice(i)
                    }
                }
            }
        }
    }
}

/** Longest name you can type for a title; 99% of catalog titles fit. */
internal const val MAX_TITLE_LENGTH = LibraryEdits.MAX_TITLE_CHARS

/**
 * START A PROGRAM (DISK_BROWSER_DESIGN.md, "START A TITLE DIRECTLY"): one row
 * per program that can be started, its name, file and type, and START. START
 * boots the disk and starts that program, skipping the disk's menu.
 */
@Composable
fun StartProgramDialog(
    rows: List<StartPrograms.Row>,
    programs: ProgramReaders,
    unlinked: List<String> = emptyList(),
    onStart: (StartPrograms.Row) -> Unit,
    /** PROGRAMS ON DISK, shown with the amber line: closes this and opens the card's programs. */
    onOpenPrograms: () -> Unit,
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
                        .background(PocketTheme.colors.Panel)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(row.program, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily,
                            fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(row.detail(programs), color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily,
                            fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SmallButton("▶ START") { onStart(row) }
                }
            }
        }
        Text("Skips the disk's menu. A program that needs the menu to set things up first may not run: use BOOT for it.",
            color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        for (note in rows.mapNotNull { programs.startNote(it.start) }.distinct()) {
            Text(note, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        }
        // Where to fix the programs that aren't here; fixing happens only in PROGRAMS ON DISK,
        // which marks each one. A count only, however long the names are; wraps to a
        // second line so "PROGRAMS ON DISK" is never cut off.
        if (unlinked.isNotEmpty()) {
            val text = if (unlinked.size == 1) "1 program has no file. Link it in PROGRAMS ON DISK."
                else "${unlinked.size} programs have no file. Link them in PROGRAMS ON DISK."
            Text(text, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
                lineHeight = 13.sp, maxLines = 2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("CANCEL", onClick = onDismiss)
            // Wherever the amber line is, the way to fix it is one tap away.
            if (unlinked.isNotEmpty()) Box(Modifier.hintTarget(HintTarget.DIALOG_PROGRAMS_ON_DISK)) {
                SmallButton("PROGRAMS ON DISK", onClick = onOpenPrograms)
            }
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
        NameBox(text) { new ->
            text = if (new.length <= MAX_TITLE_LENGTH || new.length < text.length) new
            else new.take(maxOf(MAX_TITLE_LENGTH, text.length))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallButton("SAVE", enabled = text.isNotBlank()) { onDone(if (text == current) null else text) }
            Box(Modifier.hintTarget(HintTarget.DIALOG_ORIGINAL_NAME)) {
                SmallButton("ORIGINAL NAME") { onDone("") }
            }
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
                        DialogItem("Put back", sub = "Undo the move: back where the catalog puts it", color = PocketTheme.colors.Amber) {
                            library.putBack(disk.fileName)
                            onDone()
                        }
                    }
                }
                if (!alone) {
                    item {
                        DialogItem("New title", sub = "Make this disk a card of its own", color = PocketTheme.colors.Amber) {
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
            DialogItem("Just add it", sub = "Keep its own name", color = PocketTheme.colors.PhosphorMuted) {
                library.move(disk.fileName, from, picked)
                onDone()
            }
        }
    }
}

/** The one-line box a name is typed in. */
@Composable
private fun NameBox(text: String, onChange: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .padding(8.dp)
    ) {
        BasicTextField(
            value = text,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp),
            cursorBrush = SolidColor(PocketTheme.colors.Phosphor),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * RENAME on a folder in the plain list: its new name. [problemOf] says
 * what's wrong with a name ([FolderName]); SAVE waits until nothing is.
 * [onDone] gets the name, or null for CANCEL.
 */
@Composable
fun FolderRenameDialog(current: String, problemOf: (String) -> String?, onDone: (String?) -> Unit) {
    var text by remember { mutableStateOf(current) }
    val problem = if (text.trim() == current) null else problemOf(text)
    DialogFrame("New name for the folder $current", onDismiss = { onDone(null) }) {
        NameBox(text) { text = it }
        if (problem != null) {
            Text(problem, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("SAVE", enabled = problem == null) { onDone(text) }
            SmallButton("CANCEL") { onDone(null) }
        }
    }
}

/** A yes-or-no question: [onDone] gets true for [confirm], false for CANCEL. */
@Composable
fun ConfirmDialog(question: String, note: String, confirm: String, onDone: (Boolean) -> Unit) {
    DialogFrame(question, onDismiss = { onDone(false) }) {
        Text(note, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(confirm) { onDone(true) }
            SmallButton("CANCEL") { onDone(false) }
        }
    }
}

/** Something to tell the user, with OK. */
@Composable
fun MessageDialog(message: String, onDismiss: () -> Unit) {
    DialogFrame(message, onDismiss = onDismiss) {
        SmallButton("OK", onClick = onDismiss)
    }
}
