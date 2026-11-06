package com.pocket6502.disk.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.core.AutoStart
import com.pocket6502.disk.RunningGame
import com.pocket6502.roms.IigsRom
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import kotlinx.coroutines.Dispatchers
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
        return Reachable(ref.uri, ref.name, library.folder?.path.orEmpty() + ref.name, null)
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
    data object Rename : PageDialog
    data class MoveDisk(val disk: LibraryDisk) : PageDialog
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow for the action buttons
@Composable
fun GamePage(
    game: LibraryGame,
    library: GameLibrary,
    currentDiskPath: String?,
    currentDisk2Path: String?,
    currentHdPath: String?,
    machineRunning: Boolean,
    runningGame: RunningGame?,
    /** The IIgs ROMs in the ROM folder: what AUTO picks, and which choice can't start. */
    iigsRoms: Set<IigsRom>,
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
    val inDrives = if (playing) emptyList() else listOfNotNull(
        "D1".takeIf { currentDiskPath in diskNames },
        "D2".takeIf { currentDisk2Path in diskNames },
        "HD".takeIf { currentHdPath in diskNames }
    )

    fun boot(target: Reachable) {
        actions.onBoot(game, target.uri, target.name, target.path)
    }

    // A card the catalog doesn't know: is it a IIgs game? (IigsDisk; the
    // answer is remembered, and the cards rebuilt when it is.)
    LaunchedEffect(game.id) { library.iigsGame(game) }

    // ★ BOOT on a row: the disk BOOT starts from now on. The ★ moving to
    // that row is the confirmation.
    fun makeBoot(disk: LibraryDisk) {
        if (disk.fileName == game.bootDisk && !game.bootAsks) return
        library.setBoot(game, disk.fileName)
    }

    // START A PROGRAM: the programs that can be started, read from the card's
    // disks in this folder (DOS 3.3 only) when the page opens.
    val startProgram = actions.onStartProgram
    val startSaved = library.starts(game)
    // The rows, and the card's programs with no file (counted under the list, to say where to link them).
    val startState by produceState(emptyList<StartPrograms.Row>() to emptyList<String>(), game.id, game.contains, startSaved, startProgram != null) {
        value = if (startProgram == null || game.contains.size < 2 || game.isIIgs || game.isHardDisk) emptyList<StartPrograms.Row>() to emptyList()
        else withContext(Dispatchers.IO) {
            val dirs = game.presentDisks.mapNotNull { d -> library.readDirectory(d.fileName)?.let { d.fileName to it } }.toMap()
            val rows = StartPrograms.rows(game.contains, startSaved, dirs)
            val started = rows.map { it.program }.toSet()
            rows to game.contains.filter { it !in started }
        }
    }

    // A boot disk whose .2mg header is written backwards can't start: said
    // under BOOT before it's tried. Read from the file itself, so a fixed
    // copy clears it at once (2026-11-06).
    val bootBackwards by produceState(false, bootRow?.fileName, bootTarget?.elsewhere) {
        val name = bootRow?.fileName
        value = name != null && bootTarget?.elsewhere == null &&
            withContext(Dispatchers.IO) { library.headerBackwards(name) }
    }
    val startRows = startState.first
    fun startRow(row: StartPrograms.Row) {
        val disk = game.presentDisks.firstOrNull { it.fileName.equals(row.start.disk, ignoreCase = true) } ?: return
        val target = reach(disk) ?: return
        startProgram?.invoke(game, target.uri, target.name, target.path,
            AutoStart.Target(row.start.file, row.start.type, row.program))
    }

    Column(modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "< ALL TITLES",
                color = Pocket6502Colors.Phosphor,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp,
                modifier = Modifier.phosphorClickable(onClick = onBack).padding(vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            SmallButton("RENAME") { dialog = PageDialog.Rename }
            Spacer(Modifier.width(6.dp))
            CloseButton(onClick = actions.onDismiss)
        }

        LazyColumn(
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
                            .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(6.dp))
                    ) {
                        Cover(game, picture, stamp)
                        // No picture yet: say how to set one, on the placeholder itself.
                        if (!hasPicture && game.canStart) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .hintTarget(HintTarget.PAGE_PICTURE)
                                    .background(Pocket6502Colors.Overlay)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text("▣ NO PICTURE YET", color = Pocket6502Colors.Phosphor,
                                    fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
                                Text("While playing, tap GAME ▸ SET AS PICTURE to use the screen.",
                                    color = Pocket6502Colors.PhosphorBright,
                                    fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 12.sp)
                            }
                        }
                    }
                    if (hasPicture) {
                        SmallButton("CLEAR PICTURE") { library.clearPicture(game) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    // At most 2 lines: a compilation's name can list every title;
                    // PROGRAMS ON DISK shows them all.
                    Text(game.title, color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, fontSize = 20.sp,
                        lineHeight = 23.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    game.subtitle?.let { Text(it, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 12.sp) }
                    if (game.tags.isNotEmpty()) {
                        Text(game.tags.joinToString(" · "), color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
                    }
                    // Extras (work disks, docs, spares) aren't needed to play,
                    // so they don't count; several releases say how many.
                    val needed = game.disks.filter { !it.extra }
                    val have = needed.count { it.present }
                    val count = (if (game.missingDisks.isEmpty()) {
                        if (needed.size == 1) "1 disk" else "${needed.size} disks"
                    } else "$have of ${needed.size} disks") +
                        (if (game.releases.size > 1) " · ${game.releases.size} releases" else "")
                    val status = when {
                        playing -> " · playing now"
                        inDrives.isNotEmpty() -> " · " + inDrives.joinToString(" · ") { "in $it" }
                        else -> ""
                    }
                    Text(count + status, color = Pocket6502Colors.PhosphorMuted,
                        fontFamily = Pocket6502FontFamily, fontSize = 11.sp)

                    when {
                        !game.canStart -> Notice("Needs an Apple IIgs. This emulator runs the Apple II, II+ and IIe, so it won't start.")
                        bootTarget?.elsewhere != null -> Notice("The boot disk (${bootRow.label ?: bootRow.fileName}) is in ${bootTarget.elsewhere}.")
                        bootMovedTo != null -> Notice("The boot disk (${game.missingBootLabel}) is on the $bootMovedTo card. Put it back from there, or pick another disk to start from.")
                        game.missingBootLabel != null -> Notice("The boot disk (${game.missingBootLabel}) isn't in this folder. Pick the disk you want to start from.")
                    }

                    // Wraps onto a second line when the buttons don't fit,
                    // so none of them gets squeezed. PROGRAMS ON DISK is here with
                    // the others, for every card (a IIgs one too, even where it
                    // can't start: its programs can still be edited).
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)) {
                        if (game.canStart) {
                            if (bootRow != null && bootTarget != null) {
                                // A guess, or a disk BOOT never starts (one moved onto the card):
                                // BOOT asks once, listing every disk, and remembers the pick.
                                Box(Modifier.hintTarget(HintTarget.PAGE_BOOT, enabled = game.bootAsks)) {
                                    Cta("▶ BOOT", filled = true) {
                                        if (game.bootAsks) dialog = PageDialog.ChooseDisk(remember = true) else boot(bootTarget)
                                    }
                                }
                                // Empty for a IIgs game: START A PROGRAM is DOS 3.3's.
                                if (startRows.isNotEmpty()) Box(Modifier.hintTarget(HintTarget.PAGE_START_PROGRAM)) {
                                    Cta("▶ START A PROGRAM", filled = false) { dialog = PageDialog.StartProgram }
                                }
                            } else {
                                Cta("▶ BOOT ANOTHER DISK", filled = true) { dialog = PageDialog.ChooseDisk() }
                            }
                            Box(Modifier.hintTarget(HintTarget.PAGE_LOAD_SAVE)) {
                                Cta("★ LOAD SAVE", filled = false) { actions.onShowSaves(game) }
                            }
                        }
                        Cta("PROGRAMS ON DISK", filled = false) { actions.onEditPrograms(game) }
                    }
                    // The lit ★ BOOT on a row says which disk BOOT starts; only a
                    // guess needs saying here, as BOOT will ask.
                    if (game.canStart && game.bootAsks && bootRow != null && bootTarget != null) {
                        Text("BOOT asks which disk · or tap ☆ BOOT on one to choose",
                            color = Pocket6502Colors.Amber,
                            fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 12.sp,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                    if (bootBackwards) Box(Modifier.padding(top = 4.dp)) {
                        Notice("This disk is damaged where it came from (its .2mg header is written backwards), so it won't start. Download it again later: a fixed copy starts.")
                    }
                    if (game.isIIgs && game.canStart) {
                        IigsRomChoice(chosen = game.iigsRom, needs = bootRow?.rom, available = iigsRoms) {
                            library.setIigsRom(game, it)
                        }
                    }
                }
                }
            }
            // A line between the card's info and its list of disks.
            item(key = "disks-divider") {
                Spacer(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(1.dp).background(Pocket6502Colors.Divider))
            }
            // Several releases (original, 4am crack, san inc pack…): a heading
            // each, with its own BOOT, and the rows numbered within it.
            val sections = game.releases.ifEmpty { listOf(LibraryRelease(null, "", game.disks)) }
            // The ☆ BOOT a hint points at: the first disk that could boot but doesn't.
            val firstUnlit = if (!game.canStart) null else sections.flatMap { it.disks }.firstOrNull { d ->
                d in game.bootChoices && !(d.fileName == game.bootDisk && !game.bootAsks)
            }
            sections.forEachIndexed { s, release ->
                if (release.name.isNotEmpty()) item(key = "release-$s") {
                    val start = release.bootDisk?.let { d -> reach(d) }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = if (s == 0) 0.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(release.name.uppercase(), color = Pocket6502Colors.Amber, fontFamily = Pocket6502FontFamily,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (game.canStart && start != null) {
                            SmallButton("▶ BOOT") { boot(start) }
                        }
                    }
                }
                itemsIndexed(release.disks, key = { _, d -> d.fileName + d.present }) { index, disk ->
                val bootMark = when {
                    !game.canStart || disk !in game.bootChoices -> null
                    disk.fileName == game.bootDisk && !game.bootAsks -> BootMark.BOOTS
                    else -> BootMark.CAN_BOOT
                }
                DiskRow(
                    number = index + 1,
                    disk = disk,
                    target = reach(disk),
                    movedTo = movedTo(disk, game, library),
                    inD1 = disk.present && disk.fileName == currentDiskPath,
                    inD2 = disk.present && disk.fileName == currentDisk2Path,
                    inHd = disk.present && disk.fileName == currentHdPath,
                    isHardDisk = disk.fileName.lowercase().endsWith(".hdv"),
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
                title = if (d.remember) "Which disk do you want to start from? BOOT will start it from now on."
                else "Which disk do you want to start from?",
                choices = options.map { (disk, r) -> chooseLabel(disk, r, game, bootRow) } + "CANCEL",
                hintChoice = options.indexOfFirst { (disk, _) -> disk == bootRow }.takeIf { it >= 0 },
                onChoice = { i ->
                    close()
                    options.getOrNull(i)?.let { (disk, r) ->
                        // Only one of the card's own disks, here, is remembered.
                        if (d.remember && disk in game.bootChoices && r.elsewhere == null) {
                            library.setBoot(game, disk.fileName)
                        }
                        boot(r)
                    }
                }
            )
        }
        PageDialog.StartProgram -> StartProgramDialog(
            rows = startRows,
            unlinked = startState.second,
            onStart = { row -> close(); startRow(row) },
            onOpenPrograms = { close(); actions.onEditPrograms(game) },
            onDismiss = ::close
        )
        PageDialog.Rename -> RenameDialog(
            current = game.fullTitle,
            onDone = { name ->
                close()
                if (name != null) library.rename(game, name)
            }
        )
        is PageDialog.MoveDisk -> MoveToGameDialog(disk = d.disk, from = game, library = library, onDone = ::close)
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
        color = Pocket6502Colors.Amber,
        fontFamily = Pocket6502FontFamily,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, Pocket6502Colors.Amber.copy(alpha = 0.4f), RoundedCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * ROM on a IIgs game's page: AUTO (no choice), or the one ROM BOOT always
 * starts the game on. AUTO is the ROM the boot disk's release [needs] (the
 * catalog's: it only runs on that one), else ROM 03 if it's there, else 01.
 * Says which ROM AUTO will use, and when the one BOOT needs isn't in the
 * ROM folder (BOOT will open SYS → ROMS then).
 */
@Composable
private fun IigsRomChoice(chosen: IigsRom?, needs: IigsRom?, available: Set<IigsRom>, onChoose: (IigsRom?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 4.dp).hintTarget(HintTarget.PAGE_IIGS_ROM)) {
        Text("ROM", color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 11.sp)
        SmallButton("AUTO", active = chosen == null) { onChoose(null) }
        for (rom in IigsRom.entries) SmallButton(rom.label, active = chosen == rom) { onChoose(rom) }
    }
    val auto = IigsRom.auto(available)
    when {
        chosen != null && chosen !in available ->
            Notice("ROM ${chosen.label} isn't in your ROM folder (${chosen.fileName}). Add it in SYS → ROMS, or choose AUTO.")
        chosen == null && needs != null && needs !in available ->
            Notice("This game only runs on ROM ${needs.label}, which isn't in your ROM folder (${needs.fileName}). Add it in SYS → ROMS.")
        chosen == null && needs != null ->
            Text("AUTO starts it on ROM ${needs.label}: it only runs on that one", color = Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
        chosen == null && auto != null ->
            Text("AUTO starts it on ROM ${auto.label}", color = Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
    }
}

@Composable
private fun Cta(label: String, filled: Boolean, onClick: () -> Unit) {
    // A fixed height, text centred: a ▶ or ★ comes from a taller fallback
    // font, which would otherwise make those buttons taller than the rest.
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(CTA_HEIGHT)
            .clip(RoundedCornerShape(18.dp))
            .then(if (filled) Modifier.background(Pocket6502Colors.Phosphor) else Modifier.border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(18.dp)))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 14.dp)
    ) {
        Text(
            text = label,
            color = if (filled) Pocket6502Colors.Background else Pocket6502Colors.Phosphor,
            fontFamily = Pocket6502FontFamily,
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
    target: Reachable?,
    /** The card in this folder this missing disk was moved to, if any. */
    movedTo: String?,
    inD1: Boolean,
    inD2: Boolean,
    inHd: Boolean,
    isHardDisk: Boolean,
    onInsert: (Reachable, Int) -> Unit,
    onEject: (Int) -> Unit,
    onMove: () -> Unit,
    /** Null: no ★ BOOT (one disk, missing, or an extra). */
    bootMark: BootMark?,
    onMakeBoot: () -> Unit,
    /** Tag this row's D1 and MOVE TO TITLE for the page's hints. */
    hintsHere: Boolean = false,
    /** Tag this row's ☆ BOOT for its hint. */
    hintBootMark: Boolean = false
) {
    val missing = !disk.present
    val dim = missing && target == null
    val inDrive = inD1 || inD2 || inHd
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (missing) Modifier.border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(6.dp))
                else Modifier.background(if (inDrive) Pocket6502Colors.ActiveFill else Pocket6502Colors.PanelRaised)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$number", color = if (dim) Pocket6502Colors.PhosphorDim else Pocket6502Colors.Amber,
            fontFamily = Pocket6502FontFamily, fontSize = 12.sp, modifier = Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                disk.label ?: DiskNames.displayTitle(disk.fileName),
                color = if (dim) Pocket6502Colors.PhosphorDim else Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                when {
                    !missing -> disk.fileName
                    movedTo != null -> "on the $movedTo card"
                    target?.elsewhere != null -> "in ${target.elsewhere}"
                    else -> "not in this folder"
                },
                color = if (dim) Pocket6502Colors.PhosphorDim else Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        // Lit: the disk ▶ BOOT starts. Tapping an unlit one makes it that disk.
        bootMark?.let { mark ->
            val boots = mark == BootMark.BOOTS
            Box(Modifier.hintTarget(HintTarget.PAGE_BOOT_MARK, enabled = hintBootMark)) {
                SmallButton(if (boots) "★ BOOT" else "☆ BOOT", active = boots, onClick = onMakeBoot)
            }
        }
        // The button of the drive the disk is in is lit up; tapping a lit
        // button takes the disk out, tapping an unlit one puts it in.
        if (target != null) {
            fun toggle(inThat: Boolean, drive: Int) =
                if (inThat) onEject(drive) else onInsert(target, drive)
            if (isHardDisk) {
                SmallButton("HD", active = inHd) { toggle(inHd, 7) }
            } else {
                Box(Modifier.hintTarget(HintTarget.PAGE_D1, enabled = hintsHere)) {
                    SmallButton("D1", active = inD1) { toggle(inD1, 1) }
                }
                SmallButton("D2", active = inD2) { toggle(inD2, 2) }
            }
        }
        if (!missing) Box(Modifier.hintTarget(HintTarget.PAGE_MOVE, enabled = hintsHere)) {
            SmallButton("MOVE TO TITLE", onClick = onMove)
        }
    }
}
