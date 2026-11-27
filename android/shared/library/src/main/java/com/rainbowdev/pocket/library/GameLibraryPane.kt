package com.rainbowdev.pocket.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.landing
import com.rainbowdev.pocket.design.components.LocalFocusNet
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import com.rainbowdev.pocket.design.components.LocalFocusMemory
import com.rainbowdev.pocket.design.components.remembersFocus
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.design.FindState
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.FindBar
import com.rainbowdev.pocket.design.components.FindStateSaver
import com.rainbowdev.pocket.design.components.NoticeDialog
import com.rainbowdev.pocket.design.components.rememberUniqueKeys
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.media.DiskPlace
import com.rainbowdev.pocket.media.DriveContents
import com.rainbowdev.pocket.media.holding
import com.rainbowdev.pocket.saves.RunningGame
import kotlinx.coroutines.launch

/** What the grid and game page ask the app to do. */
class LibraryActions(
    val onOpenSubfolder: (GameLibrary.SubFolder) -> Unit,
    val onBack: () -> Unit,
    /** Put one disk in a drive, from this folder or another. */
    val onInsert: (uri: android.net.Uri, name: String, path: List<String>, drive: SlotId) -> Unit,
    /** Take the disk out of a drive. */
    val onEject: (drive: SlotId) -> Unit,
    /**
     * BOOT: start this disk now, on [machine] (the card's, settled by its
     * page: [GameLibrary.machineOf], or asked). No "a game is running"
     * question, decided 2026-10-23: tapping BOOT means you want to play that
     * game now.
     */
    val onBoot: (game: LibraryGame, machine: ModelGroup, uri: android.net.Uri, name: String, path: List<String>) -> Unit,
    /**
     * SYS → MODEL's model for each group now: with a game's own and its
     * catalog's ([LibraryGame.startsOn]), the model BOOT starts it on, whether
     * START A PROGRAM is offered ([com.rainbowdev.pocket.core.MachineModel.startsPrograms])
     * and which ROM files its ROM choices need.
     */
    val lastModels: () -> LastModels,
    /** START A PROGRAM: boot this disk on [machine] and start [target] instead of its menu. */
    val onStartProgram: (game: LibraryGame, machine: ModelGroup, uri: android.net.Uri, name: String, path: List<String>,
                        target: FamilyStart) -> Unit,
    val onShowSaves: (LibraryGame) -> Unit,
    /** PROGRAMS: the full-screen programs editor for this card. */
    val onEditPrograms: (LibraryGame) -> Unit,
    val onShowList: () -> Unit,
    val onDismiss: () -> Unit
)

/**
 * The grid's DELETE, as the list's ([ListEditing]): [selection] of cards
 * and folder tiles (a long press starts it), whether a DELETE is [busy],
 * and the [problem] the last one had.
 */
class CardEditing(
    val selection: CardSelection,
    val busy: Boolean,
    val problem: String?,
    val onToggleGame: (LibraryGame) -> Unit,
    val onToggleFolder: (GameLibrary.SubFolder) -> Unit,
    val onClear: () -> Unit,
    val onProblemSeen: () -> Unit,
    val onDelete: (CardDeletion) -> Unit
)

@Composable
fun GameLibraryPane(
    library: GameLibrary,
    /** The machine's drives, with what's in them. */
    drives: List<DriveContents>,
    machineRunning: Boolean,
    runningGame: RunningGame?,
    /** The ROM choices there for a model, for a game's ROM row ([RomCatalog.validChoices]). */
    availableRoms: (MachineModel) -> Set<RomChoice>,
    actions: LibraryActions,
    /** Selecting cards and folders to DELETE. */
    editing: CardEditing,
    modifier: Modifier = Modifier
) {
    // Everything here is the shown folder's (GameLibrary.shownFolder): while another loads, it stays whole.
    val shownFolder = library.shownFolder
    var openGameId by rememberSaveable(shownFolder) { mutableStateOf<String?>(null) }
    val gridPositions = remember { GridPositions() }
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
        // The running game is the one last booted, not whatever is in a drive it boots from.
        val running = runningGame?.bootDisk
            ?: drives.firstOrNull { it.slot.boots && it.diskName != null }?.diskName
            ?: return@LaunchedEffect
        val game = library.games.firstOrNull { g -> g.presentDisks.size > 1 && g.presentDisks.any { it.fileName == running } }
        if (game != null) openGameId = game.id
    }

    // currentId: a home-made card gets a saved id when it's first edited; the page follows it.
    val openGame = openGameId?.let { id -> library.games.firstOrNull { it.id == library.currentId(id) } }
    // A controller back from a game's page (< ALL TITLES, B): on the card it opened, the pane's last.
    val paneMemory = LocalFocusMemory.current
    val inputMode = LocalInputModeManager.current.inputMode
    var pageWasOpen by remember { mutableStateOf(false) }
    // Each landing here is announced to the screen's safety net (FocusNet), which waits for it.
    val net = LocalFocusNet.current
    LaunchedEffect(openGame == null) {
        if (openGame == null && pageWasOpen && inputMode == InputMode.Keyboard) {
            net.landing {
                withFrameNanos { }
                paneMemory?.restore()
            }
        }
        pageWasOpen = openGame != null
    }
    if (openGame != null) {
        // Back (a controller's B too): the page goes, the grid shows.
        BackHandler { openGameId = null }
        GamePage(
            game = openGame,
            library = library,
            drives = drives,
            machineRunning = machineRunning,
            runningGame = runningGame,
            availableRoms = availableRoms,
            actions = actions,
            onBack = { openGameId = null },
            modifier = modifier
        )
        return
    }

    var find by rememberSaveable(shownFolder, stateSaver = FindStateSaver) { mutableStateOf(FindState()) }
    val gridState = gridPositions.stateFor(shownFolder)
    val canGoBack = shownFolder?.hasParent == true
    // Back in a subfolder: up to its parent, as ".. (back)" does. At the top, the library closes (EmulatorScreen).
    BackHandler(enabled = canGoBack) { actions.onBack() }
    val scope = rememberCoroutineScope()
    // A controller's d-pad in the grid moves in straight lines (GridMoves): each tile's focus,
    // the one the d-pad is on, and the grid's own entry (its first tile on screen).
    val tileFocus = remember(shownFolder) { mutableMapOf<Int, FocusRequester>() }
    fun tileFocus(index: Int) = tileFocus.getOrPut(index) { FocusRequester() }
    var focusedTile by remember(shownFolder) { mutableIntStateOf(-1) }
    fun Modifier.gridTile(index: Int) =
        remembersFocus("tile $index").focusRequester(tileFocus(index)).onFocusChanged { if (it.hasFocus) focusedTile = index }
    val gridEntry = remember { FocusRequester() }
    // A controller moving between folders: the tile it pressed went with the folder it was in, so it
    // lands where FolderLanding says once the new folder shows (down, its first entry; up, the folder
    // it came out of), not on nothing.
    var shownPath by remember { mutableStateOf(shownFolder?.path) }
    LaunchedEffect(shownFolder) {
        val from = shownPath
        val to = shownFolder?.path
        shownPath = to
        val landing = if (from != null && to != null) FolderLanding.between(from, to) else null
        if (landing == null || inputMode != InputMode.Keyboard) return@LaunchedEffect
        val back = if (shownFolder?.hasParent == true) 1 else 0
        val pick = landing.pick(library.subfolders.map { it.name } + library.games.map { it.id })
        val target = (pick ?: -1) + back
        if (target < 0) return@LaunchedEffect
        net.landing {
            withFrameNanos { }
            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == target }) gridState.scrollToItem(target)
            tileFocus(target).requestFocus()
        }
    }
    val topBar = remember { FocusRow() }
    val shown = remember(library.games, find) {
        if (!find.filtering) library.games else library.games.filter { g ->
            find.matches(listOf(g.fullTitle) + g.contains + g.presentDisks.map { it.fileName })
        }
    }
    // One copy for the count, the keys and the cards: the grid reads its items
    // later than this, and library.subfolders may have changed by then (going
    // back up a folder), which made the keys too short and crashed.
    val subfolders = library.subfolders
    val folderCount = if (!find.filtering) subfolders.size + (if (canGoBack) 1 else 0) else 0
    val gameKeys = rememberUniqueKeys(shown, what = "card", prefix = "game:") { it.id }
    val folderKeys = rememberUniqueKeys(subfolders, what = "folder", prefix = "dir:") { it.documentId }
    // Selecting: what DELETE would take, and the question.
    val selection = editing.selection
    val deletion = remember(selection, library.games, subfolders) { CardDeletion.of(selection, library.games, subfolders) }
    var confirming by remember { mutableStateOf<CardDeletion?>(null) }
    // HOLD TO SELECT frames the whole grid while there's a card or folder to hold and nothing's selected.
    val canHold = selection.isEmpty && (shown.isNotEmpty() || (!find.filtering && subfolders.isNotEmpty()))
    fun tileOf(selected: Boolean, onHold: () -> Unit) = TileSelection(selected, anySelected = !selection.isEmpty, onHold = onHold)

    // A controller enters the library at the cards (the last one it was on), not at the top bar.
    Column(modifier = modifier.focusRestorer(gridEntry).padding(start = 12.dp, end = 8.dp, top = 12.dp)) {
        // Top bar. No folder name: a long one pushed the count off screen, and
        // the cards below already show where you are.
        if (!selection.isEmpty) SelectionBar(
            count = deletion.count,
            hint = HintTarget.GRID_SELECTION_BAR,
            busy = editing.busy,
            canDelete = !deletion.isEmpty,
            onDelete = { confirming = deletion },
            onCancel = editing.onClear
        ) else Row(modifier = Modifier.focusRow(topBar).fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            // A controller: ▲ lands on the bar's first button, ◀ ▶ walk it (FocusRow).
            val ready = library.status == GameLibrary.Status.READY
            if (ready) {
                FindBar(
                    find = find,
                    onChange = { find = it },
                    placeholder = "SEARCH TITLES",
                    shown = shown.size,
                    total = library.games.size,
                    findModifier = Modifier.hintTarget(HintTarget.LIBRARY_FIND).remembersFocus("find"),
                    row = topBar
                ) {
                    Text(
                        text = titleCountText(library.games.size),
                        color = PocketTheme.colors.PhosphorBright,
                        fontSize = 10.sp,
                        fontFamily = PocketTheme.fontFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.width(6.dp))
                SmallButton("REFRESH", modifier = Modifier.remembersFocus("refresh").rowItem(topBar)) { library.build() }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.width(6.dp))
            SmallButton("☰ LIST", hint = HintTarget.LIBRARY_LIST, modifier = Modifier.remembersFocus("list").rowItem(topBar), onClick = actions.onShowList)
            Spacer(Modifier.width(6.dp))
            CloseButton(modifier = Modifier.remembersFocus("close").rowItem(topBar), onClick = actions.onDismiss)
        }
        Spacer(Modifier.height(6.dp))

        when (library.status) {
            GameLibrary.Status.NOT_BUILT -> {
                val count = library.fileCountHint
                Banner(
                    text = "Title cards aren't built for this folder yet.",
                    button = if (count == null) "BUILD" else "BUILD ($count FILES)",
                    onClick = { library.build() }
                )
            }
            GameLibrary.Status.BUILDING -> {
                val (done, total) = library.progress
                Banner(
                    text = if (total > 0) "Reading your files… $done of $total" else "Reading your files…",
                    button = null,
                    onClick = {},
                    modifier = Modifier.hintTarget(HintTarget.LIBRARY_BUILDING)
                )
            }
            GameLibrary.Status.READY -> if (library.folderChanged) {
                Banner(
                    text = "Folder changed.",
                    button = "UPDATE",
                    onClick = { library.build() },
                    modifier = Modifier.hintTarget(HintTarget.LIBRARY_UPDATE)
                )
            }
            GameLibrary.Status.NO_FOLDER -> Banner(text = "No folder set.", button = null, onClick = {})
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(GRID_COLUMNS),
                state = gridState,
                modifier = Modifier.weight(1f).fillMaxHeight().hintTarget(HintTarget.GRID_CARDS, enabled = canHold)
                    .focusRequester(gridEntry)
                    .onPreviewKeyEvent { event ->
                        val step = gridStep(event) ?: return@onPreviewKeyEvent false
                        val tiles = (if (canGoBack && !find.filtering) 1 else 0) + (if (find.filtering) 0 else subfolders.size) + shown.size
                        // Off the grid's edge: Compose's own search takes the focus beside it (the drive panel, the top bar).
                        val target = GridMoves(GRID_COLUMNS, tiles).from(focusedTile, step) ?: return@onPreviewKeyEvent false
                        scope.launch {
                            if (gridState.layoutInfo.visibleItemsInfo.none { it.index == target }) gridState.scrollToItem(target)
                            tileFocus(target).requestFocus()
                        }
                        true
                    },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (canGoBack && !find.filtering) {
                    item(key = "..") { FolderCard(".. (back)", modifier = Modifier.gridTile(0), onClick = actions.onBack) }
                }
                if (!find.filtering) {
                    val foldersFrom = if (canGoBack) 1 else 0
                    items(subfolders.size, key = { folderKeys[it] }) { index ->
                        val sub = subfolders[index]
                        FolderCard(
                            sub.name,
                            modifier = Modifier.gridTile(foldersFrom + index),
                            selection = tileOf(sub.documentId in selection.folders) { editing.onToggleFolder(sub) }
                        ) { actions.onOpenSubfolder(sub) }
                    }
                }
                // Card ids come from saved edits too: never let a repeat crash the grid.
                val gamesFrom = (if (canGoBack && !find.filtering) 1 else 0) + (if (find.filtering) 0 else subfolders.size)
                items(shown.size, key = { gameKeys[it] }) { index ->
                    val game = shown[index]
                    val drive = drives.holding(game.presentDisks.mapTo(HashSet()) { it.fileName })?.slot?.label
                    GameCard(
                        game = game,
                        modifier = Modifier.gridTile(gamesFrom + index),
                        inDrive = drive,
                        picture = library.pictureFile(game),
                        pictureStamp = library.pictureStamp(game),
                        selection = tileOf(game.id in selection.games) { editing.onToggleGame(game) },
                        onClick = { onCardTap(game) { openGameId = it } }
                    )
                }
                if (library.status == GameLibrary.Status.READY && shown.isEmpty() && find.filtering) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("No title matches \"${find.needle}\"", color = PocketTheme.colors.PhosphorMuted,
                            fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            // A–Z jump strip: tap or slide; a bubble shows the letter.
            if (library.status == GameLibrary.Status.READY && shown.size > 24) {
                val letters = remember(shown) {
                    val firstIndex = LinkedHashMap<Char, Int>()
                    shown.forEachIndexed { i, g ->
                        val c = g.title.removePrefix("The ").firstOrNull()?.uppercaseChar() ?: '#'
                        firstIndex.putIfAbsent(if (c in 'A'..'Z') c else '#', i)
                    }
                    firstIndex.toList()
                }
                AlphabetStrip(
                    letters = letters,
                    onJump = { index -> scope.launch { gridState.scrollToItem(index + folderCount) } },
                    modifier = Modifier.hintTarget(HintTarget.LIBRARY_AZ)
                )
            }
        }
    }

    confirming?.let { asked ->
        ConfirmDialog(
            title = asked.title,
            message = asked.message,
            confirmLabel = "DELETE",
            onConfirm = {
                confirming = null
                editing.onDelete(asked)
            },
            onDismiss = { confirming = null }
        )
    }
    editing.problem?.let { NoticeDialog(title = "PROBLEM", message = it, onDismiss = editing.onProblemSeen) }
}

private fun onCardTap(
    game: LibraryGame,
    openPage: (String) -> Unit
) {
    // Every card opens its game page, even with one disk: the page is where
    // BOOT, the D1/D2 buttons and the picture are. Booting is one more tap.
    openPage(game.id)
}

/**
 * Top-bar buttons are all [TOP_BAR_BUTTON_HEIGHT] tall, whatever the label.
 * Symbols the Phosphor font lacks (☰ ▦ ✕ …) are drawn in a system font with
 * a taller line, which made "☰ LIST" taller than "REFRESH".
 */
val TOP_BAR_BUTTON_HEIGHT = 26.dp

/** A small framed button; [active] lights it. A [hint] can point at it. */
@Composable
fun SmallButton(
    label: String,
    enabled: Boolean = true,
    active: Boolean = false,
    hint: HintTarget? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .then(hint?.let { Modifier.hintTarget(it) } ?: Modifier)
            .height(TOP_BAR_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(5.dp))
            .then(if (active) Modifier.background(PocketTheme.colors.Phosphor) else Modifier)
            .border(1.dp, if (enabled || active) PocketTheme.colors.PhosphorMuted else PocketTheme.colors.Divider, RoundedCornerShape(5.dp))
            .phosphorClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                active -> PocketTheme.colors.Background
                enabled -> PocketTheme.colors.Phosphor
                else -> PocketTheme.colors.PhosphorDim
            },
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** The red ✕ that closes the library, its list view and a game's page. */
@Composable
fun CloseButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(TOP_BAR_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(4.dp))
            .background(PocketTheme.colors.ErrorPanelBg)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "✕",
            color = PocketTheme.colors.ErrorDark,
            fontSize = 18.sp,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun Banner(text: String, button: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, PocketTheme.colors.Amber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily, fontSize = 11.sp, modifier = Modifier.weight(1f))
        if (button != null) {
            Text(
                text = button,
                color = PocketTheme.colors.Background,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(PocketTheme.colors.Phosphor)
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

/**
 * Where the grid was scrolled to in each folder shown, while the browser is
 * open: going back up a folder, or closing a game's page, returns to it.
 */
private class GridPositions {
    /** The first card showing, and how far it's scrolled past its top. */
    private data class Position(val index: Int, val offset: Int)

    private val positions = HashMap<DiskPlace?, Position>()

    /** [folder]'s grid, where it was left; its place is kept when it leaves the screen. */
    @Composable
    fun stateFor(folder: DiskPlace?): LazyGridState {
        val state = remember(folder) {
            val at = positions[folder] ?: Position(0, 0)
            LazyGridState(at.index, at.offset)
        }
        DisposableEffect(folder, state) {
            onDispose { positions[folder] = Position(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
        }
        return state
    }
}

/** The library grid's cards a row. */
private const val GRID_COLUMNS = 4

/** The d-pad direction [event] presses, or null for any other key or a key's release. */
private fun gridStep(event: KeyEvent): GridStep? {
    if (event.type != KeyEventType.KeyDown) return null
    return when (event.key) {
        Key.DirectionUp -> GridStep.UP
        Key.DirectionDown -> GridStep.DOWN
        Key.DirectionLeft -> GridStep.LEFT
        Key.DirectionRight -> GridStep.RIGHT
        else -> null
    }
}
