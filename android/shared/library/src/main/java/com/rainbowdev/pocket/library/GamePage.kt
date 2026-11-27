package com.rainbowdev.pocket.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalInputModeManager
import com.rainbowdev.pocket.design.components.FocusRow
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.rowItem
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.media.DriveContents
import com.rainbowdev.pocket.media.taking
import com.rainbowdev.pocket.saves.RunningGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A disk the page can put in a drive: in this folder, or found in another built one. */
private data class Reachable(val uri: android.net.Uri, val name: String, val path: List<String>, val elsewhere: String?)

/**
 * The card in this folder a missing disk of [game] was moved to with MOVE TO
 * TITLE…, e.g. "Bandits". The file is still in the folder, so it isn't
 * "not in this folder"; it's put back from that card's page.
 */
private fun movedTo(disk: LibraryDisk, game: LibraryGame, library: GameLibrary): String? {
    if (disk.present) return null
    return library.games.firstOrNull { other ->
        other.id != game.id && other.presentDisks.any { it.fileName.equals(disk.fileName, ignoreCase = true) }
    }?.fullTitle
}

private fun reachable(disk: LibraryDisk, library: GameLibrary): Reachable? {
    if (disk.present) {
        val ref = library.files[disk.fileName] ?: return null
        return Reachable(ref.uri, ref.name, library.shownFolder?.path.orEmpty() + ref.name, null)
    }
    val other = library.elsewhere[disk.fileName.lowercase()] ?: return null
    return Reachable(other.uri, other.path.last(), other.path, other.where)
}

/** The one dialog a game page has open, if any. */
private sealed interface PageDialog {
    /** Which disk to start from (▶ BOOT when it asks, or ▶ BOOT ANOTHER DISK). */
    /** [remember]: opened by ▶ BOOT asking, so the pick is saved for next time. */
    data class ChooseDisk(val remember: Boolean = false) : PageDialog
    data object StartProgram : PageDialog
    /** BOOT on a disk that must be told which of its programs to start ([ProgramReader.bootChoices]). */
    data object ChooseProgram : PageDialog
    data object Rename : PageDialog
    data class MoveDisk(val disk: LibraryDisk) : PageDialog
    /** ▶ BOOT STARTS IT ON: FAMILY, MODEL and ROM. */
    data object StartsOn : PageDialog
    /** ▶ BOOT on a card whose machine is unknown (MR-c): which machine, then [target] starts on it. */
    data class ChooseMachine(val target: Reachable, val machine: CardMachine.Unknown) : PageDialog
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow for the action buttons
@Composable
fun GamePage(
    game: LibraryGame,
    library: GameLibrary,
    /** The machine's drives, with what's in them. */
    drives: List<DriveContents>,
    machineRunning: Boolean,
    runningGame: RunningGame?,
    /** The ROM choices there for a model ([RomCatalog.validChoices]): what AUTO picks, and which choice can't start. */
    availableRoms: (MachineModel) -> Set<RomChoice>,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dialog by remember { mutableStateOf<PageDialog?>(null) }

    // A disk moved to another card in this folder can't go in a drive from
    // here; anything else missing may be in another built folder.
    fun reach(disk: LibraryDisk): Reachable? =
        if (movedTo(disk, game, library) != null) null else reachable(disk, library)
    // The boot disk: the catalog's or the guessed one, else the catalog's
    // boot disk found in another built folder.
    val bootRow = game.disks.firstOrNull { it.fileName == game.bootDisk && it.present }
        ?: game.disks.firstOrNull { !it.present && it.boot && reach(it) != null }
    val bootTarget = bootRow?.let { reach(it) }
    val bootMovedTo = game.missingDisks.firstOrNull { it.boot }?.let { movedTo(it, game, library) }
    // "playing now" only for the game that was booted. A disk of this game
    // swapped into a drive mid-way through another game says which drive.
    val diskNames = game.presentDisks.map { it.fileName }.toSet()
    val playing = machineRunning && runningGame != null && runningGame.bootDisk in diskNames
    val inDrives = if (playing) emptyList() else drives.filter { it.diskName in diskNames }.map { it.slot.label }

    // BOOT starts it on its machine, its files looked at first if nothing
    // has yet; a card whose machine is unknown asks which, once.
    val pageScope = rememberCoroutineScope()
    fun boot(target: Reachable) {
        pageScope.launch {
            when (val machine = library.machineOf(game)) {
                is CardMachine.Decided -> actions.onBoot(game, machine.group, target.uri, target.name, target.path)
                is CardMachine.Unknown -> dialog = PageDialog.ChooseMachine(target, machine)
            }
        }
    }

    // A card nothing has looked at yet: which machine is it for? (The
    // answer is kept, and the cards rebuilt when it changes them.)
    LaunchedEffect(game.id) { library.machineOf(game) }

    // ★ BOOT on a row: the disk BOOT starts from now on. The ★ moving to
    // that row is the confirmation.
    fun makeBoot(disk: LibraryDisk) {
        if (disk.fileName == game.bootDisk && !game.bootAsks) return
        library.setBoot(game, disk.fileName)
    }

    // START A PROGRAM: the programs that can be started, read from the card's
    // disks in this folder (those a disk reader reads) when the page opens.
    val lastModels = actions.lastModels()
    val startsOn = game.startsOn(library.models, lastModels)
    val romChoices = startsOn?.group?.let(library.roms::choicesFor).orEmpty()
    val starts = StartsOn(
        card = game.machine,
        models = game.bootGroups.flatMap(library.models::modelsOf),
        model = game.model,
        startsOn = startsOn,
        autoModel = game.autoModel(library.models, lastModels),
        roms = romChoices,
        rom = game.romChoice,
        romNote = RomNote.of(romChoices, game.romChoice, needs = bootRow?.rom, available = startsOn?.let(availableRoms).orEmpty()),
        autoRom = RomNote.of(romChoices, GameChoice.Default, needs = bootRow?.rom, available = startsOn?.let(availableRoms).orEmpty())?.rom,
        romFiles = { rom -> startsOn?.let { library.roms.filesOf(rom, it) }.orEmpty() }
    )
    val startsPrograms = startsOn?.startsPrograms == true
    val startSaved = library.starts(game)
    val readers = library.programs.of(game.group)
    val readable = game.presentDisks.any { readers.forDisk(it.fileName) != null }
    // The rows, and the card's programs with no file (counted under the list, to say where to link them).
    val startState by produceState(emptyList<StartPrograms.Row>() to emptyList<String>(), game.id, game.contains, startSaved, startsPrograms) {
        value = if (!startsPrograms || game.contains.size < 2 || !readable) emptyList<StartPrograms.Row>() to emptyList()
        else withContext(Dispatchers.IO) {
            val dirs = game.presentDisks.mapNotNull { d -> library.readFiles(game, d.fileName)?.let { d.fileName to it } }.toMap()
            val rows = StartPrograms.rows(game.contains, startSaved, dirs)
            val started = rows.map { it.program }.toSet()
            rows to game.contains.filter { it !in started }
        }
    }

    // A boot disk that can't start (a .2mg whose header is written
    // backwards): said under BOOT before it's tried. Read from the file
    // itself, so a fixed copy clears it at once (2026-11-06).
    val bootProblem by produceState<String?>(null, bootRow?.fileName, bootTarget?.elsewhere) {
        val name = bootRow?.fileName
        value = if (name == null || bootTarget?.elsewhere != null) null
            else withContext(Dispatchers.IO) { library.startProblem(name) }
    }
    val startRows = startState.first
    /** Starts [start] as [program]: START A PROGRAM's row, or BOOT's answer when it asks which. */
    fun startProgram(start: StartFile, program: String) {
        // Programs are read only on a card whose machine is decided: its readers are that machine's.
        val group = game.group ?: return
        val disk = game.presentDisks.firstOrNull { it.fileName.equals(start.disk, ignoreCase = true) } ?: return
        val target = reach(disk) ?: return
        actions.onStartProgram(game, group, target.uri, target.name, target.path, readers.start(start, program))
    }

    // BOOT on a disk that must be told which program to start: the disk's own
    // programs, read from it as the page opens (none set up in PROGRAMS needed),
    // each named as the card's PROGRAMS name it where they do.
    val bootPrograms by produceState(emptyList<StartPrograms.Row>(), bootRow?.fileName, game.contains, startSaved, startsPrograms) {
        val disk = bootRow?.fileName
        value = if (disk == null || !startsPrograms) emptyList()
        else withContext(Dispatchers.IO) {
            val files = library.readFiles(game, disk) ?: return@withContext emptyList()
            val choices = readers.bootChoices(disk, files) ?: return@withContext emptyList()
            StartPrograms.bootRows(choices, game.contains, startSaved, mapOf(disk to files))
        }
    }

    // A controller: the page opens on its first action (▶ BOOT); its rows of buttons (the top bar, the
    // actions, a disk's) light up from the row with ◀ ▶ (FocusRow).
    val topBar = remember { FocusRow() }
    val actionRow = remember { FocusRow() }
    val firstAction = remember { FocusRequester() }
    // ▲ ▼ among a release's disk rows keep to the same button (DiskRowMoves): each button's focus, by
    // its row's key and what it is. As in the grid, a row not on screen is scrolled to, then focused.
    val listState = rememberLazyListState()
    val diskFocus = remember { mutableMapOf<Pair<String, DiskButton>, FocusRequester>() }
    fun diskFocus(row: String, button: DiskButton) = diskFocus.getOrPut(row to button) { FocusRequester() }
    fun focusDisk(from: String, rowsOn: Int, to: String, button: DiskButton) {
        pageScope.launch {
            val items = listState.layoutInfo.visibleItemsInfo
            val target = items.firstOrNull { it.key == from }?.let { it.index + rowsOn }
            if (target != null && items.none { it.index == target }) listState.scrollToItem(target)
            diskFocus(to, button).requestFocus()
        }
    }
    val inputMode = LocalInputModeManager.current.inputMode
    // Once as the page opens (not again when a rename gives a home-made card its saved id).
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) {
            withFrameNanos { }
            firstAction.requestFocus()
        }
    }
    Column(modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Row(modifier = Modifier.focusRow(topBar).fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "< ALL TITLES",
                color = PocketTheme.colors.Phosphor,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 12.sp,
                modifier = Modifier.rowItem(topBar, 0).phosphorClickable(onClick = onBack).padding(vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            SmallButton("RENAME", modifier = Modifier.rowItem(topBar, 1)) { dialog = PageDialog.Rename }
            Spacer(Modifier.width(6.dp))
            CloseButton(modifier = Modifier.rowItem(topBar, 2), onClick = actions.onDismiss)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                // The picture, big (screen B), with CLEAR PICTURE when one is set.
                val picture = library.pictureFile(game)
                val stamp = library.pictureStamp(game)
                val hasPicture = remember(picture, stamp) { picture?.exists() == true }
                Column(modifier = Modifier.width(210.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(280f / 192f)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(6.dp))
                    ) {
                        Cover(game, picture, stamp)
                        // No picture yet: say how to set one, on the placeholder itself.
                        if (!hasPicture) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .hintTarget(HintTarget.PAGE_PICTURE)
                                    .background(PocketTheme.colors.Overlay)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("▣ NO PICTURE YET", color = PocketTheme.colors.Phosphor,
                                    fontFamily = PocketTheme.fontFamily, fontSize = 10.sp)
                                Text("While playing, tap SAVES ▸ SET AS PICTURE to use the screen.",
                                    color = PocketTheme.colors.PhosphorBright,
                                    fontFamily = PocketTheme.fontFamily, fontSize = 10.sp, lineHeight = 12.sp)
                            }
                        }
                    }
                    if (hasPicture) {
                        SmallButton("CLEAR PICTURE") { library.clearPicture(game) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    // At most 2 lines: a compilation's name can list every title;
                    // PROGRAMS shows them all.
                    Text(game.title, color = PocketTheme.colors.Phosphor, fontFamily = PocketTheme.fontFamily, fontSize = 20.sp,
                        lineHeight = 23.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    // Extras (work disks, docs, spares) aren't needed to play,
                    // so they don't count; several releases say how many.
                    val needed = game.disks.filter { !it.extra }
                    val have = needed.count { it.present }
                    val count = (if (game.missingDisks.isEmpty()) {
                        if (needed.size == 1) "1 file" else "${needed.size} files"
                    } else "$have of ${needed.size} files") +
                        (if (game.releases.size > 1) " · ${game.releases.size} releases" else "")
                    val status = when {
                        playing -> " · playing now"
                        inDrives.isNotEmpty() -> " · " + inDrives.joinToString(" · ") { "in $it" }
                        else -> ""
                    }
                    // The game's details: subtitle and files on one line, and its tags.
                    Text(listOfNotNull(game.subtitle, count + status).joinToString(" · "), color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = PocketTheme.fontFamily, fontSize = 11.sp)
                    if (game.tags.isNotEmpty()) {
                        Text(game.tags.joinToString(" · "), color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp)
                    }

                    when {
                        bootTarget?.elsewhere != null -> Notice("The boot file (${bootRow.label ?: bootRow.fileName}) is in ${bootTarget.elsewhere}.")
                        bootMovedTo != null -> Notice("The boot file (${game.missingBootLabel}) is on the $bootMovedTo card. Put it back from there, or pick another file to start from.")
                        game.missingBootLabel != null -> Notice("The boot file (${game.missingBootLabel}) isn't in this folder. Pick the file you want to start from.")
                    }

                    // Wraps onto a second line when the buttons don't fit,
                    // so none of them gets squeezed.
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.focusRow(actionRow).padding(top = 4.dp)) {
                        // Numbered among the actions shown; the first is where the page opens.
                        var action = 0
                        fun nextAction(): Modifier {
                            val at = action++
                            val item = Modifier.rowItem(actionRow, at)
                            return if (at == 0) item.focusRequester(firstAction) else item
                        }
                        if (bootRow != null && bootTarget != null) {
                            // A guess, or a disk BOOT never starts (one moved onto the card):
                            // BOOT asks once, listing every disk, and remembers the pick.
                            Box(Modifier.hintTarget(HintTarget.PAGE_BOOT, enabled = game.bootAsks)) {
                                Cta("▶ BOOT", filled = true, nextAction()) {
                                    when {
                                        game.bootAsks -> dialog = PageDialog.ChooseDisk(remember = true)
                                        bootPrograms.isNotEmpty() -> dialog = PageDialog.ChooseProgram
                                        else -> boot(bootTarget)
                                    }
                                }
                            }
                            // Empty for a IIgs game: START A PROGRAM is DOS 3.3's.
                            if (startRows.isNotEmpty()) Box(Modifier.hintTarget(HintTarget.PAGE_START_PROGRAM)) {
                                Cta("▶ START A PROGRAM", filled = false, nextAction()) { dialog = PageDialog.StartProgram }
                            }
                        } else {
                            Cta("▶ CHOOSE WHAT TO BOOT", filled = true, nextAction()) { dialog = PageDialog.ChooseDisk() }
                        }
                        Box(Modifier.hintTarget(HintTarget.PAGE_LOAD_SAVE)) {
                            Cta("★ LOAD SAVE", filled = false, nextAction()) { actions.onShowSaves(game) }
                        }
                        Cta("PROGRAMS", filled = false, nextAction()) { actions.onEditPrograms(game) }
                    }
                    // What ▶ BOOT starts it on, under BOOT: the card only matters to BOOT.
                    StartsOnLine(starts) { dialog = PageDialog.StartsOn }
                    starts.romProblem?.let { problem -> Notice(problem) }
                    // The lit ★ BOOT on a row says which disk BOOT starts; when it's
                    // a guess, BOOT asks (its hint says so).
                    bootProblem?.let { problem ->
                        Box(Modifier.padding(top = 4.dp)) { Notice(problem) }
                    }
                }
                }
            }
            // A line between the card's info and its list of disks.
            item(key = "disks-divider") {
                Spacer(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(PocketTheme.colors.Divider))
            }
            // Several releases (original, 4am crack, san inc pack…): a heading
            // each, with its own BOOT, and the rows numbered within it.
            val sections = game.releases.ifEmpty { listOf(LibraryRelease(null, "", game.disks)) }
            // The ☆ BOOT a hint points at: the first disk that could boot but doesn't.
            val firstUnlit = sections.flatMap { it.disks }.firstOrNull { d ->
                d in game.bootChoices && !(d.fileName == game.bootDisk && !game.bootAsks)
            }
            sections.forEachIndexed { s, release ->
                if (release.name.isNotEmpty()) item(key = "release-$s") {
                    val start = release.bootDisk?.let { d -> reach(d) }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = if (s == 0) 0.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(release.name.uppercase(), color = PocketTheme.colors.Amber, fontFamily = PocketTheme.fontFamily,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (start != null) {
                            SmallButton("▶ BOOT") { boot(start) }
                        }
                    }
                }
                val rows = release.disks.map { disk ->
                    val bootMark = when {
                        disk !in game.bootChoices -> null
                        disk.fileName == game.bootDisk && !game.bootAsks -> BootMark.BOOTS
                        else -> BootMark.CAN_BOOT
                    }
                    val target = reach(disk)
                    val takers = disk.holds?.let(drives::taking).orEmpty()
                    val buttons = DiskButton.of(bootMark != null, if (target != null) takers.map { it.slot.id } else emptyList(), disk.present)
                    ShownDisk(disk, bootMark, target, takers, buttons)
                }
                val keys = rows.map { diskKey(it.disk) }
                val moves = DiskRowMoves(rows.map { it.buttons })
                itemsIndexed(rows, key = { index, _ -> keys[index] }) { index, row ->
                val disk = row.disk
                val bootMark = row.bootMark
                DiskRow(
                    number = index + 1,
                    disk = disk,
                    name = disk.label ?: library.folderRules.naming.displayTitle(disk.fileName),
                    target = row.target,
                    movedTo = movedTo(disk, game, library),
                    drives = row.drives,
                    buttons = row.buttons,
                    focusOf = { button -> diskFocus(keys[index], button) },
                    onStep = { button, down ->
                        val to = if (down) moves.below(index, button) else moves.above(index, button)
                        to?.let { focusDisk(keys[index], it.row - index, keys[it.row], it.button) } != null
                    },
                    onInsert = { t, drive -> actions.onInsert(t.uri, t.name, t.path, drive) },
                    onEject = actions.onEject,
                    onMove = { dialog = PageDialog.MoveDisk(disk) },
                    bootMark = bootMark,
                    onMakeBoot = { makeBoot(disk) },
                    // The page's hints point at the first row's buttons.
                    hintsHere = s == 0 && index == 0,
                    hintBootMark = bootMark == BootMark.CAN_BOOT && disk == firstUnlit
                )
                }
            }
        }
    }

    fun close() { dialog = null }
    when (val d = dialog) {
        null -> {}
        is PageDialog.ChooseDisk -> {
            // Extras don't start the game; with several releases, say which.
            val options = game.disks.filter { !it.extra || game.disks.all { x -> x.extra } }
                .mapNotNull { x -> reach(x)?.let { x to it } }
            ChoiceDialog(
                title = if (d.remember) "Which one do you want to start from? BOOT will start it from now on."
                else "Which one do you want to start from?",
                choices = options.map { (disk, r) -> chooseLabel(disk, r, game, bootRow) },
                hintChoice = options.indexOfFirst { (disk, _) -> disk == bootRow }.takeIf { it >= 0 },
                onChoice = { i ->
                    close()
                    val (disk, r) = options[i]
                    // Only one of the card's own disks, here, is remembered.
                    if (d.remember && disk in game.bootChoices && r.elsewhere == null) {
                        library.setBoot(game, disk.fileName)
                    }
                    boot(r)
                },
                onCancel = ::close
            )
        }
        PageDialog.StartProgram -> StartProgramDialog(
            rows = startRows,
            programs = readers,
            unlinked = startState.second,
            onStart = { row -> close(); startProgram(row.start, row.program) },
            onOpenPrograms = { close(); actions.onEditPrograms(game) },
            onDismiss = ::close
        )
        // As BOOT asks which disk: the same question, of the disk's programs, every time.
        PageDialog.ChooseProgram -> ChoiceDialog(
            title = "Which program do you want to start?",
            choices = bootPrograms.map { it.program },
            onChoice = { i ->
                close()
                val row = bootPrograms[i]
                startProgram(row.start, row.program)
            },
            onCancel = ::close
        )
        PageDialog.Rename -> RenameDialog(
            current = game.fullTitle,
            onDone = { name ->
                close()
                if (name != null) library.rename(game, name)
            }
        )
        is PageDialog.MoveDisk -> MoveToGameDialog(disk = d.disk, from = game, library = library, onDone = ::close)
        PageDialog.StartsOn -> StartsOnDialog(
            starts = starts,
            onFamily = { library.setFamily(game, it) },
            onModel = { library.setModel(game, it) },
            onRom = { library.setRomChoice(game, it) },
            onDismiss = ::close
        )
        is PageDialog.ChooseMachine -> {
            // The likely one (most of the folder's other files are for it) first.
            val likely = d.machine.likely
            val machines = listOfNotNull(likely) + d.machine.tied.filter { it != likely }
            ChoiceDialog(
                title = "Which machine is it for? BOOT will start it on that one from now on. " +
                    "You can change it under ▶ BOOT uses.",
                choices = machines.map { if (it == likely) "${it.title} · LIKELY" else it.title },
                onChoice = { i ->
                    close()
                    val machine = machines[i]
                    library.setMachine(game, machine)
                    actions.onBoot(game, machine, d.target.uri, d.target.name, d.target.path)
                },
                onCancel = ::close
            )
        }
    }
}

/** A disk row's ★ BOOT: lit on the disk ▶ BOOT starts, unlit on the others it could. */
private enum class BootMark { BOOTS, CAN_BOOT }

/**
 * A row of the "Which disk?" list: ▶ on the disk BOOT starts (the usual
 * pick); the release when there are several; where it is when it's in
 * another folder. A disk the catalog doesn't know as this game's (moved in)
 * shows its file name: its label alone ("Disk 1") could be any game's.
 */
private fun chooseLabel(disk: LibraryDisk, at: Reachable, game: LibraryGame, bootRow: LibraryDisk?): String {
    val name = if (disk.set == null && game.inCatalog) disk.fileName else disk.label ?: disk.fileName
    return (if (disk == bootRow) "▶ " else "") +
        (if (game.releases.size > 1) disk.release?.let { "$it · " }.orEmpty() else "") +
        name + (at.elsewhere?.let { " (in $it)" } ?: "")
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        color = PocketTheme.colors.Amber,
        fontFamily = PocketTheme.fontFamily,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.Amber.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun Cta(label: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // A fixed height, text centred: a ▶ or ★ comes from a taller fallback
    // font, which would otherwise make those buttons taller than the rest.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(CTA_HEIGHT)
            .clip(RoundedCornerShape(18.dp))
            .then(if (filled) Modifier.background(PocketTheme.colors.Phosphor) else Modifier.border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(18.dp)))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        Text(
            text = label,
            color = if (filled) PocketTheme.colors.Background else PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Every game page button's height, whatever its label. */
private val CTA_HEIGHT = 36.dp

@Composable
private fun DiskRow(
    number: Int,
    disk: LibraryDisk,
    /** Its label, else a title from its file name. */
    name: String,
    target: Reachable?,
    /** The card in this folder this missing disk was moved to, if any. */
    movedTo: String?,
    /** The drives that take it, a button each. */
    drives: List<DriveContents>,
    /** What the row shows, left to right ([DiskButton.of]). */
    buttons: List<DiskButton>,
    /** Each button's focus, for a controller's ▲ ▼ to land on. */
    focusOf: (DiskButton) -> FocusRequester,
    /** ▲ (down false) or ▼ from a button: true when it moved to another disk's row. */
    onStep: (DiskButton, down: Boolean) -> Boolean,
    onInsert: (Reachable, SlotId) -> Unit,
    onEject: (SlotId) -> Unit,
    onMove: () -> Unit,
    /** Null: no ★ BOOT (one disk, missing, or an extra). */
    bootMark: BootMark?,
    onMakeBoot: () -> Unit,
    /** Tag this row's first drive button and MOVE TO TITLE for the page's hints. */
    hintsHere: Boolean = false,
    /** Tag this row's ☆ BOOT for its hint. */
    hintBootMark: Boolean = false
) {
    val missing = !disk.present
    val dim = missing && target == null
    fun isIn(drive: DriveContents) = !missing && drive.diskName == disk.fileName
    val inDrive = drives.any(::isIn)
    // A controller: ◀ ▶ walk the buttons (FocusRow); ▲ ▼ go to the same button on the next disk's
    // row (onStep), and into the rows from elsewhere on a row's first button.
    val row = remember { FocusRow() }
    fun Modifier.diskButton(button: DiskButton) =
        rowItem(row, buttons.indexOf(button))
            .focusRequester(focusOf(button))
            .onKeyEvent { event ->
                event.type == KeyEventType.KeyDown && when (event.key) {
                    Key.DirectionUp -> onStep(button, false)
                    Key.DirectionDown -> onStep(button, true)
                    else -> false
                }
            }
    Row(
        modifier = Modifier
            .focusRow(row)
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (missing) Modifier.border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(6.dp))
                else Modifier.background(if (inDrive) PocketTheme.colors.ActiveFill else PocketTheme.colors.PanelRaised)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$number", color = if (dim) PocketTheme.colors.PhosphorDim else PocketTheme.colors.Amber,
            fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, modifier = Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                name,
                color = if (dim) PocketTheme.colors.PhosphorDim else PocketTheme.colors.PhosphorBright,
                fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                when {
                    !missing -> disk.fileName
                    movedTo != null -> "on the $movedTo card"
                    target?.elsewhere != null -> "in ${target.elsewhere}"
                    else -> "not in this folder"
                },
                color = if (dim) PocketTheme.colors.PhosphorDim else PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        val firstDrive = buttons.firstOrNull { it is DiskButton.Drive }
        for (button in buttons) when (button) {
            // Lit: the disk ▶ BOOT starts. Tapping an unlit one makes it that disk.
            DiskButton.Boot -> {
                val boots = bootMark == BootMark.BOOTS
                SmallButton(if (boots) "★ BOOT" else "☆ BOOT", active = boots,
                    hint = HintTarget.PAGE_BOOT_MARK.takeIf { hintBootMark }, modifier = Modifier.diskButton(button), onClick = onMakeBoot)
            }
            // The button of the drive the disk is in is lit up; tapping a lit
            // button takes the disk out, tapping an unlit one puts it in.
            is DiskButton.Drive -> {
                val drive = drives.first { it.slot.id == button.slot }
                val inThat = isIn(drive)
                SmallButton(drive.slot.label, active = inThat, hint = HintTarget.PAGE_DRIVE.takeIf { hintsHere && button == firstDrive },
                    modifier = Modifier.diskButton(button)) {
                    val reached = checkNotNull(target) { "a drive's button shows only for a disk that can be reached (DiskButton.of)" }
                    if (inThat) onEject(button.slot) else onInsert(reached, button.slot)
                }
            }
            DiskButton.Move ->
                SmallButton("MOVE TO TITLE", hint = HintTarget.PAGE_MOVE.takeIf { hintsHere }, modifier = Modifier.diskButton(button), onClick = onMove)
        }
    }
}

/** A disk's row as the page shows it: worked out once, for the row and for the d-pad's moves between rows. */
private class ShownDisk(
    val disk: LibraryDisk,
    val bootMark: BootMark?,
    val target: Reachable?,
    val drives: List<DriveContents>,
    val buttons: List<DiskButton>
)

/** A disk row's key in the page's list. */
private fun diskKey(disk: LibraryDisk) = disk.fileName + disk.present
