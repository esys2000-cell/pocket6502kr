package com.pocket6502.disk.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.components.rememberUniqueKeys
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import kotlinx.coroutines.launch
import com.pocket6502.core.AutoStart
import com.pocket6502.disk.RunningGame
import com.pocket6502.core.Pocket6502Constants

/** What the grid and game page ask the app to do. */
class LibraryActions(
    val onOpenSubfolder: (GameLibrary.SubFolder) -> Unit,
    val onBack: () -> Unit,
    /** Put one disk in a drive (1, 2 or 7), from this folder or another. */
    val onInsert: (uri: android.net.Uri, name: String, path: List<String>, drive: Int) -> Unit,
    /** Take the disk out of a drive (1, 2 or 7). */
    val onEject: (drive: Int) -> Unit,
    /**
     * BOOT: start this disk now. No "a game is running" question, decided
     * 2026-10-23: tapping BOOT means you want to play that game now.
     */
    val onBoot: (game: LibraryGame, uri: android.net.Uri, name: String, path: List<String>) -> Unit,
    /**
     * START A PROGRAM: boot this disk and start [target] instead of its menu.
     * Null when it can't be offered (the original Apple II model, whose ROM
     * waits at the monitor instead of booting).
     */
    val onStartProgram: ((game: LibraryGame, uri: android.net.Uri, name: String, path: List<String>,
                        target: AutoStart.Target) -> Unit)? = null,
    val onShowSaves: (LibraryGame) -> Unit,
    /** PROGRAMS ON DISK: the full-screen programs editor for this card. */
    val onEditPrograms: (LibraryGame) -> Unit,
    val onShowList: () -> Unit,
    val onDismiss: () -> Unit
)

@Composable
fun GameLibraryPane(
    library: GameLibrary,
    canGoBack: Boolean,
    currentDiskPath: String?,
    currentDisk2Path: String?,
    currentHdPath: String?,
    machineRunning: Boolean,
    runningGame: RunningGame?,
    actions: LibraryActions,
    modifier: Modifier = Modifier
) {
    var openGameId by rememberSaveable(library.folder) { mutableStateOf<String?>(null) }
    // Mid-game, open on the running game's page once per browser opening
    // (GameLibrary.takeRunningGamePage), not on every folder or LIST → GRID.
    LaunchedEffect(library.folder, library.shownFolder, library.status, library.games, runningGame) {
        if (library.runningGamePageFor == null) return@LaunchedEffect
        if (!machineRunning || library.folder != library.runningGamePageFor) {
            library.takeRunningGamePage(null)
            return@LaunchedEffect
        }
        // Wait until this folder's saved cards are shown (or there are none).
        if (library.shownFolder != library.folder) return@LaunchedEffect
        when (library.status) {
            GameLibrary.Status.READY -> Unit
            GameLibrary.Status.NOT_BUILT, GameLibrary.Status.NO_FOLDER -> { library.takeRunningGamePage(null); return@LaunchedEffect }
            GameLibrary.Status.BUILDING -> return@LaunchedEffect
        }
        if (!library.takeRunningGamePage(library.folder)) return@LaunchedEffect
        // The running game is the one last booted, not whatever is in D1.
        val running = runningGame?.bootDisk ?: currentDiskPath ?: currentHdPath ?: return@LaunchedEffect
        val game = library.games.firstOrNull { g -> g.presentDisks.size > 1 && g.presentDisks.any { it.fileName == running } }
        if (game != null) openGameId = game.id
    }

    // currentId: a home-made card gets a saved id when it's first edited; the page follows it.
    val openGame = openGameId?.let { id -> library.games.firstOrNull { it.id == library.currentId(id) } }
    if (openGame != null) {
        GamePage(
            game = openGame,
            library = library,
            currentDiskPath = currentDiskPath,
            currentDisk2Path = currentDisk2Path,
            currentHdPath = currentHdPath,
            machineRunning = machineRunning,
            runningGame = runningGame,
            actions = actions,
            onBack = { openGameId = null },
            modifier = modifier
        )
        return
    }

    var query by rememberSaveable(library.folder) { mutableStateOf("") }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val shown = remember(library.games, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) library.games else library.games.filter { g ->
            g.fullTitle.lowercase().contains(q) || g.contains.any { it.lowercase().contains(q) } ||
                g.presentDisks.any { it.fileName.lowercase().contains(q) }
        }
    }
    // One copy for the count, the keys and the cards: the grid reads its items
    // later than this, and library.subfolders may have changed by then (going
    // back up a folder), which made the keys too short and crashed.
    val subfolders = library.subfolders
    val folderCount = if (query.isBlank()) subfolders.size + (if (canGoBack) 1 else 0) else 0
    val gameKeys = rememberUniqueKeys(shown, what = "card", prefix = "game:") { it.id }
    val folderKeys = rememberUniqueKeys(subfolders, what = "folder", prefix = "dir:") { it.documentId }

    Column(modifier = modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp)) {
        // Top bar. No folder name: a long one pushed the count off screen, and
        // the cards below already show where you are.
        Row(modifier = Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            if (library.status == GameLibrary.Status.READY) {
                Text(
                    text = titleCountText(library.games.size),
                    color = Pocket6502Colors.PhosphorBright,
                    fontSize = 10.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(8.dp))
                SearchBox(query, { query = it }, Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                SmallButton("REFRESH") { library.build() }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.width(6.dp))
            SmallButton("☰ LIST", onClick = actions.onShowList)
            Spacer(Modifier.width(6.dp))
            CloseButton(onClick = actions.onDismiss)
        }
        Spacer(Modifier.height(6.dp))

        when (library.status) {
            GameLibrary.Status.NOT_BUILT -> {
                val count = library.fileCountHint
                Banner(
                    text = "Title cards aren't built for this folder yet.",
                    button = if (count == null) "BUILD" else "BUILD ($count DISKS)",
                    onClick = { library.build() }
                )
            }
            GameLibrary.Status.BUILDING -> {
                val (done, total) = library.progress
                Banner(text = if (total > 0) "Reading your disks… $done of $total" else "Reading your disks…", button = null, onClick = {})
            }
            GameLibrary.Status.READY -> if (library.folderChanged) {
                Banner(text = "Folder changed.", button = "UPDATE", onClick = { library.build() })
            }
            GameLibrary.Status.NO_FOLDER -> Banner(text = "No folder set.", button = null, onClick = {})
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                state = gridState,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (canGoBack && query.isBlank()) {
                    item(key = "..") { FolderCard(".. (back)", actions.onBack) }
                }
                if (query.isBlank()) {
                    items(subfolders.size, key = { folderKeys[it] }) { index ->
                        val sub = subfolders[index]
                        FolderCard(sub.name) { actions.onOpenSubfolder(sub) }
                    }
                }
                // Card ids come from saved edits too: never let a repeat crash the grid.
                items(shown.size, key = { gameKeys[it] }) { index ->
                    val game = shown[index]
                    val mark = when {
                        currentDiskPath != null && game.presentDisks.any { it.fileName == currentDiskPath } -> "IN D1"
                        currentDisk2Path != null && game.presentDisks.any { it.fileName == currentDisk2Path } -> "IN D2"
                        currentHdPath != null && game.presentDisks.any { it.fileName == currentHdPath } -> "IN HD"
                        else -> null
                    }
                    GameCard(
                        game = game,
                        driveMark = mark,
                        picture = library.pictureFile(game),
                        pictureStamp = library.pictureStamp(game),
                        onClick = { onCardTap(game) { openGameId = it } }
                    )
                }
                if (library.status == GameLibrary.Status.READY && shown.isEmpty() && query.isNotBlank()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("No title matches \"$query\"", color = Pocket6502Colors.PhosphorMuted,
                            fontFamily = Pocket6502FontFamily, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            // A–Z jump strip.
            if (library.status == GameLibrary.Status.READY && shown.size > 24) {
                val letters = remember(shown) {
                    val firstIndex = LinkedHashMap<Char, Int>()
                    shown.forEachIndexed { i, g ->
                        val c = g.title.removePrefix("The ").firstOrNull()?.uppercaseChar() ?: '#'
                        firstIndex.putIfAbsent(if (c in 'A'..'Z') c else '#', i)
                    }
                    firstIndex
                }
                // Every letter gets an equal slice of the height (the whole slice
                // is its tap target), and the text is shrunk to fit that slice, so
                // all 27 fit on a short landscape phone or with a large system
                // font. Never bigger than 9sp.
                BoxWithConstraints(modifier = Modifier.width(22.dp).fillMaxHeight()) {
                    val density = LocalDensity.current
                    val fontSize = with(density) {
                        val slice = maxHeight.toPx() / letters.size.coerceAtLeast(1)
                        minOf(9.sp.toPx(), slice * 0.8f).toSp()
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        letters.forEach { (letter, index) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .phosphorClickable {
                                        scope.launch { gridState.scrollToItem(index + folderCount) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter.toString(),
                                    color = Pocket6502Colors.PhosphorMuted,
                                    fontFamily = Pocket6502FontFamily,
                                    fontSize = fontSize,
                                    lineHeight = fontSize,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }

}

private fun onCardTap(
    game: LibraryGame,
    openPage: (String) -> Unit
) {
    // Every card opens its game page, even with one disk: the page is where
    // BOOT, the D1/D2 buttons and the picture are. Booting is one more tap.
    openPage(game.id)
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text("SEARCH", color = Pocket6502Colors.PhosphorDim, fontFamily = Pocket6502FontFamily, fontSize = 11.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(Pocket6502Constants.MAX_SEARCH_LENGTH)) },
            singleLine = true,
            textStyle = TextStyle(color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, fontSize = 12.sp),
            cursorBrush = SolidColor(Pocket6502Colors.Phosphor),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Top-bar buttons are all [TOP_BAR_BUTTON_HEIGHT] tall, whatever the label.
 * Symbols the Phosphor font lacks (☰ ▦ ✕ …) are drawn in a system font with
 * a taller line, which made "☰ LIST" taller than "REFRESH".
 */
val TOP_BAR_BUTTON_HEIGHT = 26.dp

@Composable
fun SmallButton(label: String, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(TOP_BAR_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(5.dp))
            .then(if (active) Modifier.background(Pocket6502Colors.Phosphor) else Modifier)
            .border(1.dp, if (enabled || active) Pocket6502Colors.PhosphorMuted else Pocket6502Colors.Divider, RoundedCornerShape(5.dp))
            .phosphorClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                active -> Pocket6502Colors.Background
                enabled -> Pocket6502Colors.Phosphor
                else -> Pocket6502Colors.PhosphorDim
            },
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** The red ✕ that closes the library, its list view and a game's page. */
@Composable
fun CloseButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(TOP_BAR_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(4.dp))
            .background(Pocket6502Colors.ErrorPanelBg)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "✕",
            color = Pocket6502Colors.ErrorDark,
            fontSize = 18.sp,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun Banner(text: String, button: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, Pocket6502Colors.Amber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = Pocket6502Colors.Amber, fontFamily = Pocket6502FontFamily, fontSize = 11.sp, modifier = Modifier.weight(1f))
        if (button != null) {
            Text(
                text = button,
                color = Pocket6502Colors.Background,
                fontFamily = Pocket6502FontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Pocket6502Colors.Phosphor)
                    .phosphorClickable(onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

/** Most the top bar counts to; past it, "9999+". */
internal const val MAX_SHOWN_TITLE_COUNT = 9999

/**
 * "1 TITLE", "28 TITLES", "9999+ TITLES": never longer than 12 characters, so
 * it always fits however many cards a folder has. "TITLES", not "GAMES":
 * cards can be utilities, demos or data disks.
 */
internal fun titleCountText(count: Int): String = when {
    count == 1 -> "1 TITLE"
    count > MAX_SHOWN_TITLE_COUNT -> "$MAX_SHOWN_TITLE_COUNT+ TITLES"
    else -> "${count.coerceAtLeast(0)} TITLES"
}
