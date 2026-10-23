package com.pocket6502.disk.library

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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

@Composable
private fun DialogFrame(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Pocket6502Colors.PanelRaised)
                .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, color = Pocket6502Colors.PhosphorBright, fontFamily = Pocket6502FontFamily, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 4.dp))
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
        LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(choices.size) { i ->
                DialogItem(choices[i], color = if (i == choices.lastIndex && choices[i] == "CANCEL") Pocket6502Colors.PhosphorMuted else Pocket6502Colors.Phosphor) {
                    onChoice(i)
                }
            }
        }
    }
}

/** Longest name you can type for a title; 99% of catalog titles fit. */
internal const val MAX_TITLE_LENGTH = 80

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
            LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                items(others, key = { it.id }) { game ->
                    DialogItem(game.fullTitle, sub = if (game.presentDisks.size == 1) "1 disk" else "${game.presentDisks.size} disks") {
                        if (game.missingDisks.isNotEmpty()) target = game
                        else { library.move(disk.fileName, from, game); onDone() }
                    }
                }
            }
        }
    } else {
        DialogFrame("As which disk of ${picked.title}?", onDismiss = onDone) {
            picked.missingDisks.forEach { missing ->
                DialogItem(missing.label ?: missing.fileName, sub = if (missing.boot) "boot disk" else null) {
                    library.move(disk.fileName, from, picked, missing.fileName)
                    onDone()
                }
            }
            DialogItem("Just add it", sub = "Keep its own name", color = Pocket6502Colors.PhosphorMuted) {
                library.move(disk.fileName, from, picked)
                onDone()
            }
        }
    }
}

/** Long-press on a card. */
@Composable
fun CardMenu(game: LibraryGame, library: GameLibrary, onOpen: () -> Unit, onDismiss: () -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    when {
        renaming -> RenameDialog(game.fullTitle) { name ->
            if (name != null) library.rename(game, name)
            onDismiss()
        }
        moving -> MoveToGameDialog(game.presentDisks.first(), game, library, onDone = onDismiss)
        else -> DialogFrame(game.fullTitle, onDismiss = onDismiss) {
            DialogItem("Open title page") { onDismiss(); onOpen() }
            DialogItem("RENAME") { renaming = true }
            if (game.presentDisks.size == 1) DialogItem("MOVE TO TITLE…") { moving = true }
            DialogItem("CANCEL", color = Pocket6502Colors.PhosphorMuted, onClick = onDismiss)
        }
    }
}
