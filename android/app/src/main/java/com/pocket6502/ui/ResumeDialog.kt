@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.window.DialogProperties
import com.pocket6502.core.AppleModel
import com.pocket6502.disk.GameBookmark
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RESUME? after the app was closed: the screen when the user left, the game,
 * the model and when. A choice has to be made, so tapping outside or Back
 * doesn't close it.
 */
@Composable
fun ResumeDialog(
    session: GameBookmark,
    onResume: () -> Unit,
    onStartFresh: () -> Unit
) {
    val savedAt = Date(session.createdAt ?: session.lastPlayed)
    val model = session.appleModelId?.let { AppleModel.fromNativeId(it) }
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "RESUME?",
                    color = Pocket6502Colors.Phosphor,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookmarkThumbnail(
                        thumbnailPath = session.thumbnailPath,
                        modifier = Modifier
                            .width(150.dp)
                            .aspectRatio(280f / 192f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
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
                        Spacer(Modifier.height(6.dp))
                        listOfNotNull(
                            model?.let { "APPLE ${it.label.uppercase()}" },
                            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(savedAt).uppercase(),
                            SimpleDateFormat("h:mm a", Locale.getDefault()).format(savedAt).uppercase()
                        ).forEach { line ->
                            Text(
                                line,
                                color = Pocket6502Colors.PhosphorDim,
                                fontFamily = Pocket6502FontFamily,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                        DriveNotes(session)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onStartFresh) {
                        Text("START FRESH", fontFamily = Pocket6502FontFamily)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onResume) {
                        Text("RESUME", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}

/**
 * What's in the drives: every filled drive with its full file name. A disk of
 * another game (swapped in mid-game) is amber; the game's own are dim. With
 * no disk at all (the game runs from memory), says so. Long names scroll,
 * like the game name above.
 */
@Composable
fun DriveNotes(bookmark: GameBookmark) {
    if (bookmark.bootDisk != null && bookmark.noDisksInDrives) {
        Text("No disks in the drives", color = Pocket6502Colors.PhosphorDim,
            fontFamily = Pocket6502FontFamily, fontSize = 11.sp, maxLines = 1)
        return
    }
    val others = bookmark.otherGameDrives.toSet()
    val drives = listOfNotNull(
        bookmark.diskName.takeIf { it.isNotEmpty() }?.let { "D1" to it },
        bookmark.disk2Name?.let { "D2" to it },
        bookmark.hdName?.let { "HD" to it }
    )
    for (drive in drives) {
        DriveLine(
            drive.first, drive.second,
            color = if (drive in others) Pocket6502Colors.Amber else Pocket6502Colors.PhosphorDim,
            fontSize = 11.sp
        )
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
