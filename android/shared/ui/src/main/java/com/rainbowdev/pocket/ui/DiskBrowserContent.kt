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
import com.rainbowdev.pocket.core.slotFor
import com.rainbowdev.pocket.design.components.NoticeDialog
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.design.hints.HintCover
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.library.DiskFileList
import com.rainbowdev.pocket.library.DiskInUse
import com.rainbowdev.pocket.library.DiskLibrary
import com.rainbowdev.pocket.library.DriveControls
import com.rainbowdev.pocket.library.GameLibraryPane
import com.rainbowdev.pocket.library.LibraryActions
import com.rainbowdev.pocket.library.LibraryGame
import com.rainbowdev.pocket.library.ListEditing
import com.rainbowdev.pocket.library.ProgramsOnDiskScreen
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
    // The list shows every machine's files, as the folder holds them; a tap puts one this
    // model uses in the highlighted drive, or the slot that takes it (slotFor), and says
    // why for one it can't (OtherMachineFile).
    val model = emuState.machine.model
    var otherMachineFile by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { browser.released() } }
    // PROGRAMS ON DISK covers the whole browser (drive panel too), sliding down
    // from the top like the app's other screens.
    var editingPrograms by remember { mutableStateOf<LibraryGame?>(null) }
    val scope = rememberCoroutineScope()
    fun boot(game: LibraryGame, uri: android.net.Uri, name: String, path: List<String>, start: FamilyStart?) {
        // Keep only drives holding disks of this same game.
        val names = game.presentDisks.map { it.fileName }.toSet()
        val keep = buildSet {
            emulator.slots.forEach { if (emuState.drives.diskIn(it.id) in names) add(it.id) }
        }
        scope.launch {
            // A card the catalog doesn't know may be for another machine (a
            // IIgs game): usually already checked when its page opened.
            val group = browser.library.groupOf(game)
            emulator.bootActions.bootGame(GameBoot(
                uri = uri.toString(), name = name, folderPath = path.joinToString("/"),
                keepDrives = keep,
                title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet(),
                group = group, model = game.model,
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
    Box {
    DiskLibrary(
        list = DiskFileList(
            subfolders = browser.subfolders,
            files = browser.files,
            canGoBack = browser.canGoBack,
            onOpenFile = { doc ->
                if (choosing != null) {
                    choosing.onChosen(Uri.parse(doc.uri), doc.name, browser.pathOf(doc.name))
                    browser.finishChoosing()
                } else {
                    val slot = model.slots.slotFor(doc.name, emulator.slot(targetDrive))
                    if (slot != null) {
                        emulator.loadDiskFromUri(Uri.parse(doc.uri), doc.name, slot.id, browser.pathOf(doc.name))
                    } else {
                        otherMachineFile = OtherMachineFile.message(model, emulator.machines.makersTaking(doc.name))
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
        onDismiss = { browser.close() },
        // Choosing a disk for something else: the plain list, without the game grid.
        gameGrid = if (choosing != null) null else { modifier, onShowList ->
            GameLibraryPane(
                library = browser.library,
                canGoBack = browser.canGoBack,
                drives = drives,
                machineRunning = emuState.machine.emuRunning,
                runningGame = emuState.runningGame,
                availableRoms = { model -> RomCatalog.validChoices(emuState.roms.statuses, model) },
                actions = LibraryActions(
                    onOpenSubfolder = { sub -> browser.openSubfolder(sub.name, sub.documentId) },
                    onBack = { browser.goBack() },
                    onInsert = { uri, name, path, drive ->
                        emulator.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                    },
                    onEject = { drive -> emulator.ejectDrive(drive) },
                    onBoot = { game, uri, name, path -> boot(game, uri, name, path, null) },
                    lastModels = { emuState.machine.lastModels },
                    onStartProgram = { game, uri, name, path, target -> boot(game, uri, name, path, target) },
                    onShowSaves = { game -> onShowSaves(game.presentDisks.map { it.fileName }.toSet()) },
                    onEditPrograms = { game -> editingPrograms = game },
                    onShowList = onShowList,
                    onDismiss = { browser.close() },
                    onDrumStep = emulator.haptics::dialTick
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
                ProgramsOnDiskScreen(game, browser.library, onDone = { editingPrograms = null })
            }
        }
    }
    otherMachineFile?.let { message ->
        NoticeDialog(title = OtherMachineFile.TITLE, message = message, onDismiss = { otherMachineFile = null })
    }
    }
}
