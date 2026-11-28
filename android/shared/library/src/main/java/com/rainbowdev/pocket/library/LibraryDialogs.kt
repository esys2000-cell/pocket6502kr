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
import com.rainbowdev.pocket.design.components.screenEntry
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.rainbowdev.pocket.design.components.TypingBox
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.DialogFrame
import com.rainbowdev.pocket.design.components.DialogItem
import com.rainbowdev.pocket.design.components.PopupButton
import com.rainbowdev.pocket.design.components.rememberUniqueKeys
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme

/**
 * A question with a few answers; [onChoice] gets the index of the one
 * chosen, [onCancel] runs for CANCEL (or Back, or a tap outside).
 * [hintChoice]: the answer a hint points at (BOOT's ▶ disk).
 */
@Composable
fun ChoiceDialog(title: String, choices: List<String>, hintChoice: Int? = null, onChoice: (Int) -> Unit, onCancel: () -> Unit) {
    DialogFrame(title, onDismiss = onCancel) {
        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(choices.size) { i ->
                Box(Modifier.hintTarget(HintTarget.DIALOG_LIKELY_DISK, enabled = i == hintChoice)) {
                    DialogItem(choices[i]) { onChoice(i) }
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
    /** PROGRAMS, shown with the amber line: closes this and opens the card's programs. */
    onOpenPrograms: () -> Unit,
    onDismiss: () -> Unit
) {
    DialogFrame(
        "Start which program?",
        onDismiss = onDismiss,
        // Wherever the amber line is, the way to fix it is one tap away.
        actions = {
            if (unlinked.isNotEmpty()) PopupButton("PROGRAMS", hint = HintTarget.DIALOG_PROGRAMS_ON_DISK, onClick = onOpenPrograms)
        }
    ) {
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
                    // A controller opens the list on the first program, not on CANCEL.
                    SmallButton("▶ START", modifier = if (i == 0) Modifier.screenEntry() else Modifier) { onStart(row) }
                }
            }
        }
        // What starting directly means on these disks, in their own systems' words (none for some).
        for (note in programs.directStartNotes(rows.map { it.start })) {
            Text(note, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        }
        for (note in rows.mapNotNull { programs.startNote(it.start) }.distinct()) {
            Text(note, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
        }
        // Where to fix the programs that aren't here; fixing happens only in PROGRAMS,
        // which marks each one. A count only, however long the names are; wraps to a
        // second line so "PROGRAMS" is never cut off.
        if (unlinked.isNotEmpty()) {
            val text = if (unlinked.size == 1) "1 program has no file. Link it in PROGRAMS."
                else "${unlinked.size} programs have no file. Link them in PROGRAMS."
            Text(text, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp,
                lineHeight = 13.sp, maxLines = 2)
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
    ConfirmDialog(
        title = "Name shown for this title (your files aren't changed)",
        titleColor = PocketTheme.colors.PhosphorBright,
        content = {
            NameBox(text) { new ->
                text = if (new.length <= MAX_TITLE_LENGTH || new.length < text.length) new
                else new.take(maxOf(MAX_TITLE_LENGTH, text.length))
            }
        },
        confirmLabel = "SAVE",
        confirmEnabled = text.isNotBlank(),
        onConfirm = { onDone(if (text == current) null else text) },
        extraLabel = "ORIGINAL NAME",
        extraHint = HintTarget.DIALOG_ORIGINAL_NAME,
        onExtra = { onDone("") },
        onDismiss = { onDone(null) }
    )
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
                        DialogItem("Put back", sub = "Undo the move and put it back on the card it came from", color = PocketTheme.colors.Amber) {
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
    // A controller lands on the box and presses A to type (TypingBox).
    TypingBox(modifier = Modifier.fillMaxWidth()) { fieldModifier, done ->
        BasicTextField(
            value = text,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp),
            cursorBrush = SolidColor(PocketTheme.colors.Phosphor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { done() }),
            modifier = fieldModifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(5.dp))
                .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
                .padding(8.dp)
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
    ConfirmDialog(
        title = "New name for the folder $current",
        titleColor = PocketTheme.colors.PhosphorBright,
        content = {
            NameBox(text) { text = it }
            if (problem != null) {
                Spacer(Modifier.height(6.dp))
                Text(problem, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 13.sp)
            }
        },
        confirmLabel = "SAVE",
        confirmEnabled = problem == null,
        onConfirm = { onDone(text) },
        onDismiss = { onDone(null) }
    )
}
