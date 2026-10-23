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

private fun reachable(disk: LibraryDisk, library: GameLibrary): Reachable? {
    if (disk.present) {
        val ref = library.files[disk.fileName] ?: return null
        return Reachable(ref.uri, ref.name, library.folder?.path.orEmpty() + ref.name, null)
    }
    val other = library.elsewhere[disk.fileName.lowercase()] ?: return null
    return Reachable(other.uri, other.path.last(), other.path, other.folderName)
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

    // The boot disk: the catalog's or the guessed one, else the catalog's
    // boot disk found in another built folder.
    val bootRow = game.disks.firstOrNull { it.fileName == game.bootDisk && it.present }
        ?: game.disks.firstOrNull { !it.present && it.boot && reachable(it, library) != null }
    val bootTarget = bootRow?.let { reachable(it, library) }
    // "playing now" only for the game that was booted. A disk of this game
    // swapped into a drive mid-way through another game says which drive.
    val diskNames = game.presentDisks.map { it.fileName }.toSet()
    val playing = machineRunning && runningGame != null && runningGame.bootDisk in diskNames
    val inDrives = if (playing) emptyList() else listOfNotNull(
        "D1".takeIf { currentDiskPath in diskNames },
        "D2".takeIf { currentDisk2Path in diskNames },
        "HD".takeIf { currentHdPath in diskNames }
    )

    fun boot(disk: LibraryDisk, target: Reachable) {
        // No "a game is running" question: picking a game means you want it.
        actions.onBoot(game, target.uri, target.name, target.path, false)
    }

    Column(modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "< ALL TITLES",
                color = Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp,
                modifier = Modifier.phosphorClickable(onClick = onBack).padding(vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            SmallButton("RENAME") { renaming = true }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "✕",
                color = Pocket6502Colors.ErrorDark,
                fontSize = 18.sp,
                fontFamily = Pocket6502FontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Pocket6502Colors.ErrorPanelBg)
                    .phosphorClickable(onClick = actions.onDismiss)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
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
                    Text(game.title, color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, fontSize = 20.sp, lineHeight = 23.sp)
                    game.subtitle?.let { Text(it, color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 12.sp) }
                    if (game.tags.isNotEmpty()) {
                        Text(game.tags.joinToString(" · "), color = Pocket6502Colors.PhosphorMuted, fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
                    }
                    if (game.contains.size > 1) {
                        Text("On this disk: " + game.contains.joinToString(" · "), color = Pocket6502Colors.PhosphorBright,
                            fontFamily = Pocket6502FontFamily, fontSize = 11.sp)
                    }
                    val count = if (game.missingDisks.isEmpty()) {
                        if (game.disks.size == 1) "1 disk" else "${game.disks.size} disks"
                    } else "${game.presentDisks.size} of ${game.disks.size} disks"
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
                        game.missingBootLabel != null -> Notice("The boot disk (${game.missingBootLabel}) isn't in this folder. Pick the disk you want to start from.")
                    }

                    if (!game.isIIgs) {
                        // Wraps onto a second line when the buttons don't fit,
                        // so none of them gets squeezed.
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)) {
                            if (bootRow != null && bootTarget != null) {
                                Cta("▶ BOOT", filled = true) { boot(bootRow, bootTarget) }
                                if (!game.bootSure) Cta("CHOOSE…", filled = false) { choosing = true }
                            } else {
                                Cta("▶ BOOT ANOTHER DISK…", filled = true) { choosing = true }
                            }
                            Cta("★ LOAD SAVE", filled = false) { actions.onShowSaves(game) }
                        }
                        // Which file BOOT starts, so same-named disks (.dsk
                        // and .zip) can't surprise; and whether it's a guess.
                        if (bootRow != null && bootTarget != null) {
                            Text("Starts: ${bootRow.fileName}", color = Pocket6502Colors.PhosphorBright,
                                fontFamily = Pocket6502FontFamily, fontSize = 10.sp, lineHeight = 12.sp,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp))
                            if (!game.bootSure) {
                                Text("(a guess · CHOOSE… to pick another)", color = Pocket6502Colors.Amber,
                                    fontFamily = Pocket6502FontFamily, fontSize = 10.sp)
                            }
                        }
                    }
                }
                }
            }
            itemsIndexed(game.disks, key = { _, d -> d.fileName + d.present }) { index, disk ->
                DiskRow(
                    number = index + 1,
                    disk = disk,
                    target = reachable(disk, library),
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

    if (choosing) {
        val options = game.disks.mapNotNull { d -> reachable(d, library)?.let { d to it } }
        ChoiceDialog(
            title = "Which disk do you want to start from?",
            choices = options.map { (d, r) -> (d.label ?: d.fileName) + (r.elsewhere?.let { " (in $it)" } ?: "") } + "CANCEL",
            onChoice = { i ->
                choosing = false
                options.getOrNull(i)?.let { (d, r) -> boot(d, r) }
            }
        )
    }

    if (renaming) {
        RenameDialog(
            current = game.fullTitle,
            onDone = { name ->
                renaming = false
                if (name != null) library.rename(game.id, name)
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
    Text(
        text = label,
        color = if (filled) Pocket6502Colors.Background else Pocket6502Colors.Phosphor,
        fontFamily = Pocket6502FontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .then(if (filled) Modifier.background(Pocket6502Colors.Phosphor) else Modifier.border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(18.dp)))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun DiskRow(
    number: Int,
    disk: LibraryDisk,
    target: Reachable?,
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
        if (!missing) SmallButton("MOVE TO TITLE…", onClick = onMove)
    }
}
