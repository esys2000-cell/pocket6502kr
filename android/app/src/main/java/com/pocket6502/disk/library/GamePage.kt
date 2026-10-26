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
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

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

@OptIn(ExperimentalLayoutApi::class) // FlowRow for the action buttons
@Composable
fun GamePage(
    game: LibraryGame,
    library: GameLibrary,
    currentDiskPath: String?,
    currentDisk2Path: String?,
    currentHdPath: String?,
    machineRunning: Boolean,
    runningGame: com.pocket6502.disk.RunningGame?,
    actions: LibraryActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var choosing by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<LibraryDisk?>(null) }
    var startingTitle by remember { mutableStateOf(false) }

    // A disk moved to another card in this folder can't go in a drive from
    // here; anything else missing may be in another built folder.
    fun reach(disk: LibraryDisk): Reachable? =
        if (movedTo(disk, game, library) != null) null else reachable(disk, library)
    // The boot disk: the catalog's or the guessed one, else the catalog's
    // boot disk found in another built folder.
    val bootRow = game.disks.firstOrNull { it.fileName == game.bootDisk && it.present }
        ?: game.disks.firstOrNull { !it.present && it.boot && reach(it) != null }
    val bootTarget = bootRow?.let { reach(it) }
    // BOOT asks which disk when its pick is a guess, or when the card has a
    // disk it never starts (one moved on): two taps, but every disk reachable.
    val bootAsks = !game.bootSure || game.hasDisksBootSkips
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

    // START A TITLE…: the titles that can be started, read from the card's
    // disks in this folder (DOS 3.3 only) when the page opens.
    val startTitle = actions.onStartTitle
    val startSaved = library.starts(game)
    // The rows, and the card's titles with no file (counted under the list, to say where to link them).
    val startState by produceState(emptyList<StartTitles.Row>() to emptyList<String>(), game.id, game.contains, startSaved, startTitle != null) {
        value = if (startTitle == null || game.contains.size < 2 || game.isIIgs || game.isHardDisk) emptyList<StartTitles.Row>() to emptyList()
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val dirs = game.presentDisks.mapNotNull { d -> library.readDirectory(d.fileName)?.let { d.fileName to it } }.toMap()
            val rows = StartTitles.rows(game.contains, startSaved, dirs)
            val started = rows.map { it.title }.toSet()
            rows to game.contains.filter { it !in started }
        }
    }
    val startRows = startState.first
    fun startRow(row: StartTitles.Row) {
        val disk = game.presentDisks.firstOrNull { it.fileName.equals(row.start.disk, ignoreCase = true) } ?: return
        val target = reach(disk) ?: return
        startTitle?.invoke(game, target.uri, target.name, target.path,
            com.pocket6502.core.AutoStart.Target(row.start.file, row.start.type, row.title))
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
            SmallButton("RENAME") { renaming = true }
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
                        if (!hasPicture && !game.isIIgs) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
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
                    // TITLES ON DISK shows them all.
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
                        game.isIIgs -> Notice("Needs an Apple IIgs. This emulator runs the Apple II, II+ and IIe, so it won't start.")
                        bootTarget?.elsewhere != null -> Notice("The boot disk (${bootRow.label ?: bootRow.fileName}) is in ${bootTarget.elsewhere}.")
                        bootMovedTo != null -> Notice("The boot disk (${game.missingBootLabel}) is on the $bootMovedTo card. Put it back from there, or pick another disk to start from.")
                        game.missingBootLabel != null -> Notice("The boot disk (${game.missingBootLabel}) isn't in this folder. Pick the disk you want to start from.")
                    }

                    // Wraps onto a second line when the buttons don't fit,
                    // so none of them gets squeezed. TITLES ON DISK is here with
                    // the others, for every card (IIgs too: it can't boot, but its
                    // titles can still be edited).
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)) {
                        if (!game.isIIgs) {
                            if (bootRow != null && bootTarget != null) {
                                // A guess, or a disk BOOT never starts (one moved onto the card):
                                // BOOT asks, listing every disk, so each can still be started.
                                Cta("▶ BOOT", filled = true) { if (bootAsks) choosing = true else boot(bootTarget) }
                                if (startRows.isNotEmpty()) Cta("▶ START A PROGRAM", filled = false) { startingTitle = true }
                            } else {
                                Cta("▶ BOOT ANOTHER DISK", filled = true) { choosing = true }
                            }
                            Cta("★ LOAD SAVE", filled = false) { actions.onShowSaves(game) }
                        }
                        Cta("PROGRAMS ON DISK", filled = false) { actions.onEditTitles(game) }
                    }
                    if (!game.isIIgs) {
                        // Which file BOOT starts, so same-named disks (.dsk
                        // and .zip) can't surprise; and whether it's a guess.
                        if (bootRow != null && bootTarget != null) {
                            Text("Starts: ${bootRow.fileName}", color = Pocket6502Colors.PhosphorBright,
                                fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 12.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp))
                            if (bootAsks) {
                                Text(if (!game.bootSure) "(a guess · BOOT asks which disk)" else "(BOOT asks which disk)",
                                    color = Pocket6502Colors.Amber,
                                    fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
                            }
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
            sections.forEachIndexed { s, release ->
                if (release.name.isNotEmpty()) item(key = "release-$s") {
                    val start = release.bootDisk?.let { d -> reach(d) }
                    Row(modifier = Modifier.fillMaxWidth().padding(top = if (s == 0) 0.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(release.name.uppercase(), color = Pocket6502Colors.Amber, fontFamily = Pocket6502FontFamily,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (!game.isIIgs && start != null) {
                            SmallButton("▶ BOOT") { boot(start) }
                        }
                    }
                }
                itemsIndexed(release.disks, key = { _, d -> d.fileName + d.present }) { index, disk ->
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
                    onMove = { moving = disk }
                )
                }
            }
        }
    }

    if (choosing) {
        // Extras don't start the game; with several releases, say which.
        val options = game.disks.filter { !it.extra || game.disks.all { d -> d.extra } }
            .mapNotNull { d -> reach(d)?.let { d to it } }
        ChoiceDialog(
            title = "Which disk do you want to start from?",
            choices = options.map { (d, r) ->
                // A disk the catalog doesn't know as this game's (moved in) shows its
                // file name: its label alone ("Disk 1") could be any game's.
                val name = if (d.set == null && game.inCatalog) d.fileName else d.label ?: d.fileName
                // ▶ marks the disk "Starts:" names, the usual pick.
                (if (d == bootRow) "▶ " else "") +
                (if (game.releases.size > 1) d.release?.let { "$it · " }.orEmpty() else "") +
                    name + (r.elsewhere?.let { " (in $it)" } ?: "")
            } + "CANCEL",
            onChoice = { i ->
                choosing = false
                options.getOrNull(i)?.let { (_, r) -> boot(r) }
            }
        )
    }

    if (startingTitle) {
        StartTitleDialog(
            rows = startRows,
            unlinked = startState.second,
            onStart = { row -> startingTitle = false; startRow(row) },
            onOpenTitles = { startingTitle = false; actions.onEditTitles(game) },
            onDismiss = { startingTitle = false }
        )
    }

    if (renaming) {
        RenameDialog(
            current = game.fullTitle,
            onDone = { name ->
                renaming = false
                if (name != null) library.rename(game, name)
            }
        )
    }

    moving?.let { disk ->
        MoveToGameDialog(disk = disk, from = game, library = library, onDone = { moving = null })
    }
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
    onMove: () -> Unit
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
        // The button of the drive the disk is in is lit up; tapping a lit
        // button takes the disk out, tapping an unlit one puts it in.
        if (target != null) {
            fun toggle(inThat: Boolean, drive: Int) =
                if (inThat) onEject(drive) else onInsert(target, drive)
            if (isHardDisk) {
                SmallButton("HD", active = inHd) { toggle(inHd, 7) }
            } else {
                SmallButton("D1", active = inD1) { toggle(inD1, 1) }
                SmallButton("D2", active = inD2) { toggle(inD2, 2) }
            }
        }
        if (!missing) SmallButton("MOVE TO TITLE", onClick = onMove)
    }
}
