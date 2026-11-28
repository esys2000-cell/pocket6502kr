@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.LocalFocusLandings
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.saves.GameBookmark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CONTINUE after the app was closed, on the start screen: the screen when
 * the user left, the game, the model and when. Tap it to carry on; nothing
 * waits for it: the toolbar works, and starting anything else hides it
 * (the session stays in ▶ LOAD as AUTOSAVE SESSION). ✕ hides it too.
 */
/**
 * The last session CONTINUE offers on the start screen, while it shows:
 * nothing running, ROM SETUP not up, and not resumed at once (AUTO RESUME).
 */
internal val EmulatorUiState.continueOffered: GameBookmark?
    get() = session.offer?.takeIf { !it.atOnce && !machine.emuRunning && !roms.showSetup }?.session

@Composable
fun ContinuePanel(
    session: GameBookmark,
    /** The machine's slots, for the drive lines' labels. */
    slots: List<MediaSlot>,
    /** What the session's model id names. */
    models: ModelCatalog,
    onContinue: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val savedAt = Date(session.createdAt ?: session.lastPlayed)
    val model = session.modelId?.let(models::byStoredId)
    val shape = RoundedCornerShape(8.dp)
    // A controller on the start screen begins here, the one thing it offers: in d-pad mode the panel
    // takes the focus as it shows, or as the d-pad is first used (Compose's own first pick, by
    // distance, was VIEW). ▶ reaches ✕ (FocusRow); ▼ goes down to the bar.
    val row = remember { FocusRow() }
    val panel = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    val landings = LocalFocusLandings.current
    LaunchedEffect(inputMode) {
        if (inputMode == InputMode.Keyboard) landings?.land { panel.requestFocus() }
    }
    Box(
        modifier = modifier
            .focusRow(row)
            .rowItem(row)
            .focusRequester(panel)
            .widthIn(max = 420.dp)
            .background(PocketTheme.colors.Panel, shape)
            .border(1.dp, PocketTheme.colors.Phosphor, shape)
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
                    color = PocketTheme.colors.Phosphor,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(2.dp))
                // One line; long names scroll, as in the save state list.
                Text(
                    session.gameDisplayName.uppercase(),
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    listOfNotNull(
                        model?.fullName?.uppercase(),
                        SimpleDateFormat("d MMM h:mm a", Locale.getDefault()).format(savedAt).uppercase()
                    ).joinToString(" · "),
                    color = PocketTheme.colors.PhosphorDim,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                DriveNotes(session, slots)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                "✕",
                color = PocketTheme.colors.PhosphorDim,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.Top)
                    .rowItem(row)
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
fun DriveNotes(bookmark: GameBookmark, slots: List<MediaSlot>) {
    if (bookmark.bootDisk != null && bookmark.noDisksInDrives) {
        // Wraps rather than cutting: next to the picture the column is narrow.
        Text("Nothing in the drives", color = PocketTheme.colors.PhosphorDim,
            fontFamily = PocketTheme.fontFamily, fontSize = 11.sp, maxLines = 2)
        return
    }
    SavedDriveLines(bookmark, slots, fontSize = 11.sp)
}

/** Each of [slots] that [bookmark] has a disk in, in their order: "D1: lode_runner.dsk". */
@Composable
fun SavedDriveLines(bookmark: GameBookmark, slots: List<MediaSlot>, fontSize: TextUnit) {
    for (slot in slots) {
        val name = bookmark.media[slot.id]?.name ?: continue
        DriveLine(slot.label, name, color = PocketTheme.colors.Phosphor, fontSize = fontSize)
    }
}

/**
 * "D1: ultima_v_britannia.dsk": the drive label stays put and only the file
 * name scrolls when it's too long, so you can always see which drive it is.
 */
@Composable
fun DriveLine(drive: String, fileName: String, color: Color, fontSize: TextUnit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$drive: ", color = color, fontFamily = PocketTheme.fontFamily, fontSize = fontSize,
            maxLines = 1, softWrap = false)
        Text(
            fileName,
            color = color,
            fontFamily = PocketTheme.fontFamily,
            fontSize = fontSize,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false).basicMarquee(iterations = Int.MAX_VALUE)
        )
    }
}
