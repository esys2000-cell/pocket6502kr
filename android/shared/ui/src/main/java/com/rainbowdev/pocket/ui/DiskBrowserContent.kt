package com.rainbowdev.pocket.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.ModelGroup
import com.rainbowdev.pocket.design.components.NoticeDialog
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.design.hints.HintCover
import com.rainbowdev.pocket.library.CardEditing
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.library.DiskFileList
import com.rainbowdev.pocket.library.DiskInUse
import com.rainbowdev.pocket.library.DiskLibrary
import com.rainbowdev.pocket.library.DriveControls
import com.rainbowdev.pocket.library.GameLibraryPane
import com.rainbowdev.pocket.library.LibraryActions
import com.rainbowdev.pocket.library.LibraryGame
import com.rainbowdev.pocket.library.ListEditing
import com.rainbowdev.pocket.library.ProgramsScreen
import com.rainbowdev.pocket.media.DriveContents
import com.rainbowdev.pocket.media.target
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.saves.GameBoot
import kotlinx.coroutines.launch

/**
 * The disk browser's content: the plain list and the game grid, wired to
 * [browser] (what's shown) and [emulator] (putting disks in, BOOT).
 */
@Composable
fun DiskBrowserContent(
    browser: DiskBrowserViewModel,
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    onSetFolder: () -> Unit,
    onShowSaves: (diskNames: Set<String>) -> Unit
) {
    val drives = DriveContents.of(emuState.machine.model.slots, emuState.drives::diskIn)
    val targetDrive = drives.target(browser.targetDrive)
    val choosing = browser.choosing
    // The list shows every machine's files; a tap on one this model can't use says why (FileTap).
    var refused by remember { mutableStateOf<FileTap.Refused?>(null) }
    DisposableEffect(Unit) { onDispose { browser.released() } }
    // PROGRAMS covers the whole browser (drive panel too), sliding down
    // from the top like the app's other screens.
    var editingPrograms by remember { mutableStateOf<LibraryGame?>(null) }
    val scope = rememberCoroutineScope()
    fun boot(game: LibraryGame, machine: ModelGroup, uri: android.net.Uri, name: String, path: List<String>, start: FamilyStart?) {
        // Keep only drives holding disks of this same game.
        val names = game.presentDisks.map { it.fileName }.toSet()
        val keep = buildSet {
            emulator.slots.forEach { if (emuState.drives.diskIn(it.id) in names) add(it.id) }
        }
        scope.launch {
            emulator.bootActions.bootGame(GameBoot(
                uri = uri.toString(), name = name, folderPath = path.joinToString("/"),
                keepDrives = keep,
                title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet(),
                groups = game.machine.autoGroupsWith(machine), model = game.model,
                catalogModel = game.catalogModelOf(browser.library.models, emuState.machine.lastModels),
                familyStart = start, romChoice = game.romChoiceFor(name), disk = game.diskIn(name)
            ))
            browser.close()
        }
    }
    fun disksInUse(drives: List<DriveContents>): List<DiskInUse> = drives.mapNotNull { drive ->
        val name = drive.diskName ?: return@mapNotNull null
        emulator.diskSource(drive.slot.id)?.let { DiskInUse(drive.slot.label, name, it) }
    }
    // The plain list on screen, one folder's whole (it lags the folder asked for while that's read).
    val listing = browser.listing
    Box {
    DiskLibrary(
        list = DiskFileList(
            subfolders = listing?.subfolders.orEmpty(),
            files = listing?.files.orEmpty(),
            playable = { doc -> listing?.playable(doc.name) != false },
            canGoBack = listing?.place?.hasParent == true,
            onOpenFile = { doc ->
                // The row is the listing's: its folder gives the disk's path.
                val path = listing?.pathOf(doc.name)
                if (listing?.playable(doc.name) == false) {
                    refused = FileTap.notPlayable(doc.name)
                } else if (choosing != null) {
                    choosing.onChosen(Uri.parse(doc.uri), doc.name, path)
                    browser.finishChoosing()
                } else {
                    when (val tap = FileTap.of(doc.name, emuState.machine.model, emulator.slot(targetDrive), emulator.machines::makersTaking)) {
                        is FileTap.Insert -> emulator.loadDiskFromUri(Uri.parse(doc.uri), doc.name, tap.slot.id, path)
                        is FileTap.Refused -> refused = tap
                    }
                }
            },
            onOpenFolder = { folder -> browser.openSubfolder(folder.name, folder.documentId) },
            onBack = { browser.goBack() },
            // Choosing a disk for something else: no RENAME or DELETE.
            editing = if (choosing != null) null else ListEditing(
                selected = browser.selected,
                busy = browser.editing,
                problem = browser.problem,
                onToggle = browser::toggleSelected,
                onClear = browser::clearSelection,
                onProblemSeen = browser::problemSeen,
                onRename = { folder, name -> browser.rename(folder, name, disksInUse(drives)) },
                onDelete = { entries -> browser.delete(entries, disksInUse(drives)) }
            )
        ),
        drives = DriveControls(
            drives = drives,
            targetDrive = targetDrive,
            onTargetDriveChange = { browser.targetDrive = it },
            onEject = { drive -> emulator.ejectDrive(drive) },
            isWriteProtected = { drive -> emuState.drives.diskActivity.isProtected(drive) },
            onWriteProtect = emulator::setWriteProtect
        ),
        hasDiskFolder = browser.disks != null,
        downloadFolder = browser.place,
        onSetFolder = onSetFolder,
        onSaved = browser::downloadSaved,
        runningFamily = emuState.machine.model.group.family,
        onDismiss = { browser.close() },
        // Choosing a disk for something else: the plain list, without the game grid.
        gameGrid = if (choosing != null) null else { modifier, onShowList ->
            GameLibraryPane(
                library = browser.library,
                drives = drives,
                machineRunning = emuState.machine.emuRunning,
                runningGame = emuState.runningGame,
                availableRoms = { model -> RomCatalog.validChoices(emuState.roms.statuses, model) },
                editing = CardEditing(
                    selection = browser.cardSelection,
                    busy = browser.editing,
                    problem = browser.problem,
                    onToggleGame = browser::toggleCard,
                    onToggleFolder = browser::toggleFolderTile,
                    onClear = browser::clearCardSelection,
                    onProblemSeen = browser::problemSeen,
                    onDelete = { deletion -> browser.deleteCards(deletion, disksInUse(drives)) }
                ),
                actions = LibraryActions(
                    onOpenSubfolder = { sub -> browser.openSubfolder(sub.name, sub.documentId) },
                    onBack = { browser.goBack() },
                    onInsert = { uri, name, path, drive ->
                        emulator.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                    },
                    onEject = { drive -> emulator.ejectDrive(drive) },
                    onBoot = { game, machine, uri, name, path -> boot(game, machine, uri, name, path, null) },
                    lastModels = { emuState.machine.lastModels },
                    onStartProgram = { game, machine, uri, name, path, target -> boot(game, machine, uri, name, path, target) },
                    onShowSaves = { game -> onShowSaves(game.presentDisks.map { it.fileName }.toSet()) },
                    onEditPrograms = { game -> editingPrograms = game },
                    onShowList = onShowList,
                    onDismiss = { browser.close() }
                ),
                modifier = modifier
            )
        },
        familyRows = { emulator.familyScreens.DriveRows(emuState.machine.model, browser::openToChoose) },
        choosingFor = choosing?.prompt,
        onCancelChoosing = browser::finishChoosing
    )
    SlideOverlay(target = editingPrograms) { game ->
        // Keyed so a second card's editor starts fresh.
        key(game.id) {
            // Covers the title page, whose buttons stay tagged under it.
            HintCover {
                ProgramsScreen(game, browser.library, onDone = { editingPrograms = null })
            }
        }
    }
    refused?.let { tap ->
        NoticeDialog(title = tap.title, message = tap.message, onDismiss = { refused = null })
    }
    }
}
