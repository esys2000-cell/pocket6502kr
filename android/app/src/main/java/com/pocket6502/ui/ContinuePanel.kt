@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pocket6502.core.AppleModel
import com.pocket6502.disk.GameBookmark
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CONTINUE after the app was closed, on the start screen: the screen when
 * the user left, the game, the model and when. Tap it to carry on; nothing
 * waits for it: the toolbar works, and starting anything else hides it
 * (the session stays in ▶ LOAD as LAST SESSION). ✕ hides it too.
 */
@Composable
fun ContinuePanel(
    session: GameBookmark,
    onContinue: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedAt = Date(session.createdAt ?: session.lastPlayed)
    val model = session.appleModelId?.let { AppleModel.fromNativeId(it) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .widthIn(max = 420.dp)
            .background(Pocket6502Colors.Panel, shape)
            .border(1.dp, Pocket6502Colors.Phosphor, shape)
            .phosphorClickable(onClick = onContinue)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookmarkThumbnail(
                thumbnailPath = session.thumbnailPath,
                modifier = Modifier
                    .width(110.dp)
                    .aspectRatio(280f / 192f)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "▶ CONTINUE",
                    color = Pocket6502Colors.Phosphor,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(2.dp))
                // One line; long names scroll, as in the save state list.
                Text(
                    session.gameDisplayName.uppercase(),
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    listOfNotNull(
                        model?.let { "APPLE ${it.label.uppercase()}" },
                        SimpleDateFormat("d MMM h:mm a", Locale.getDefault()).format(savedAt).uppercase()
                    ).joinToString(" · "),
                    color = Pocket6502Colors.PhosphorDim,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                DriveNotes(session)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                "✕",
                color = Pocket6502Colors.PhosphorDim,
                fontFamily = Pocket6502FontFamily,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.Top)
                    .phosphorClickable(onClick = onHide)
                    .padding(6.dp)
            )
        }
    }
}

/**
 * What's in the drives: every filled drive (D1, D2, HD) with its full file
 * name, all in the same bright green. With no disk at all (the game runs from
 * memory), says so. Long names scroll, like the game name above.
 */
@Composable
fun DriveNotes(bookmark: GameBookmark) {
    if (bookmark.bootDisk != null && bookmark.noDisksInDrives) {
        // Wraps rather than cutting: next to the picture the column is narrow.
        Text("No disks in the drives", color = Pocket6502Colors.PhosphorDim,
            fontFamily = Pocket6502FontFamily, fontSize = 11.sp, maxLines = 2)
        return
    }
    val drives = listOfNotNull(
        bookmark.diskName.takeIf { it.isNotEmpty() }?.let { "D1" to it },
        bookmark.disk2Name?.let { "D2" to it },
        bookmark.hdName?.let { "HD" to it }
    )
    for (drive in drives) {
        DriveLine(drive.first, drive.second, color = Pocket6502Colors.Phosphor, fontSize = 11.sp)
    }
}

/**
 * "D1: ultima_v_britannia.dsk": the drive label stays put and only the file
 * name scrolls when it's too long, so you can always see which drive it is.
 */
@Composable
fun DriveLine(drive: String, fileName: String, color: Color, fontSize: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$drive: ", color = color, fontFamily = Pocket6502FontFamily, fontSize = fontSize,
            maxLines = 1, softWrap = false)
        Text(
            fileName,
            color = color,
            fontFamily = Pocket6502FontFamily,
            fontSize = fontSize,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false).basicMarquee(iterations = Int.MAX_VALUE)
        )
    }
}

/**
 * Turning session saving off (GAME → ON START → OFF) with a session saved:
 * keep it as a normal save in ▶ LOAD, delete it, or leave saving on. Back
 * and tapping outside are CANCEL.
 */
@Composable
fun SessionOffDialog(
    session: GameBookmark,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit
) {
    val savedAt = SimpleDateFormat("d MMM h:mm a", Locale.getDefault())
        .format(Date(session.createdAt ?: session.lastPlayed))
    Dialog(onDismissRequest = onCancel) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.widthIn(max = 420.dp).border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("TURN OFF SESSION SAVING?", color = Pocket6502Colors.Phosphor,
                    fontFamily = Pocket6502FontFamily, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your last session (${session.gameDisplayName}, $savedAt) is still saved.\n\n" +
                        "KEEP AS SAVE moves it into ▶ LOAD as a normal save state. " +
                        "DELETE removes it. Either way it won't be offered when the app starts.",
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onCancel) { Text("CANCEL", fontFamily = Pocket6502FontFamily) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onDelete) { Text("DELETE", fontFamily = Pocket6502FontFamily) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onKeep) { Text("KEEP AS SAVE", fontFamily = Pocket6502FontFamily) }
                }
            }
        }
    }
}
