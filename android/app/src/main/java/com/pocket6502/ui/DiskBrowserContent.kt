package com.pocket6502.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import com.pocket6502.hints.HintCover
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSlots
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.FamilyStart
import com.pocket6502.core.GameBoot
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.disk.DiskLibrary
import com.pocket6502.disk.SystemDiskRow
import com.pocket6502.disk.library.GameLibraryPane
import com.pocket6502.disk.library.LibraryActions
import com.pocket6502.disk.library.LibraryGame
import com.pocket6502.disk.library.ProgramsOnDiskScreen
import com.pocket6502.roms.RomCatalog
import com.pocket6502.ui.components.SlideOverlay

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
    val targetDrive = browser.targetDrive
    val choosingSystemDisk = browser.purpose == DiskBrowserViewModel.Purpose.IIGS_SYSTEM_DISK
    val filteredFiles = remember(browser.files, targetDrive, choosingSystemDisk) {
        // Any disk can be the System disk (a GS/OS hard disk image too).
        if (choosingSystemDisk) browser.files
        else emulator.slot(targetDrive).formats.let { formats -> browser.files.filter { it.extension in formats } }
    }
    DisposableEffect(Unit) { onDispose { browser.released() } }
    val onIigs = emuState.model == AppleModel.IIGS
    // The GS/OS row says MISSING if the chosen disk has gone since.
    LaunchedEffect(onIigs) { if (onIigs) emulator.checkIigsSystemDisk() }
    // PROGRAMS ON DISK covers the whole browser (drive panel too), sliding down
    // from the top like the app's other screens.
    var editingPrograms by remember { mutableStateOf<LibraryGame?>(null) }
    val scope = rememberCoroutineScope()
    fun boot(game: LibraryGame, uri: android.net.Uri, name: String, path: List<String>, start: FamilyStart?) {
        // Keep only drives holding disks of this same game.
        val names = game.presentDisks.map { it.fileName }.toSet()
        val keep = buildSet {
            emulator.slots.forEach { if (emuState.diskIn(it.id) in names) add(it.id) }
        }
        scope.launch {
            // A card the catalog doesn't know may be for another machine (a
            // IIgs game): usually already checked when its page opened.
            val group = browser.library.groupOf(game)
            emulator.bootDisk(GameBoot(
                uri = uri.toString(), name = name, folderPath = path.joinToString("/"),
                hardDisk = game.isHardDisk, keepDrives = keep,
                title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet(),
                group = group, familyStart = start, romChoice = game.romChoiceFor(name)
            ))
            browser.close()
        }
    }
    Box {
    DiskLibrary(
        diskFolderFiles = filteredFiles,
        diskFolderSubdirs = browser.subfolders,
        canGoBack = browser.canGoBack,
        downloadFolder = browser.currentFolder,
        currentDiskPath = emuState.diskIn(AppleSlots.D1.id),
        currentDisk2Path = emuState.diskIn(AppleSlots.D2.id),
        currentHdPath = emuState.diskIn(AppleSlots.HD.id),
        hasDiskFolder = browser.folderUri != null,
        targetDrive = targetDrive,
        onTargetDriveChange = { browser.targetDrive = it },
        onSelectDocument = { doc ->
            if (choosingSystemDisk) {
                emulator.chooseIigsSystemDisk(doc.uri, doc.name, browser.pathOf(doc.name))
                browser.finishChoosing()
            } else {
                emulator.loadDiskFromUri(doc.uri, doc.name, targetDrive, browser.pathOf(doc.name))
            }
        },
        onNavigateInto = { folder -> browser.openSubfolder(folder.name, folder.documentId) },
        onNavigateBack = { browser.goBack() },
        onEjectDrive = { drive -> emulator.ejectDrive(drive) },
        isWriteProtected = { drive -> emuState.diskActivity.isProtected(drive) },
        onWriteProtect = emulator::setWriteProtect,
        onSetFolder = onSetFolder,
        onRefreshFolder = { browser.downloadsAdded() },
        onDismiss = { browser.close() },
        // Choosing the System disk: the plain list, without the game grid.
        gameGrid = if (choosingSystemDisk) null else { modifier, onShowList ->
            GameLibraryPane(
                library = browser.library,
                canGoBack = browser.canGoBack,
                currentDiskPath = emuState.diskIn(AppleSlots.D1.id),
                currentDisk2Path = emuState.diskIn(AppleSlots.D2.id),
                currentHdPath = emuState.diskIn(AppleSlots.HD.id),
                machineRunning = emuState.emuRunning,
                runningGame = emuState.runningGame,
                availableRoms = remember(emuState.romStatuses) { RomCatalog.validChoices(emuState.romStatuses) },
                actions = LibraryActions(
                    onOpenSubfolder = { sub -> browser.openSubfolder(sub.name, sub.documentId) },
                    onBack = { browser.goBack() },
                    onInsert = { uri, name, path, drive ->
                        emulator.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                    },
                    onEject = { drive -> emulator.ejectDrive(drive) },
                    onBoot = { game, uri, name, path -> boot(game, uri, name, path, null) },
                    // A game starts on its group's model ([LastModels.forGame]), even from
                    // another; one that can't START A PROGRAM (the original Apple II) has none.
                    onStartProgram = if (!emuState.lastModels.forGame(null).startsPrograms) null
                        else { game, uri, name, path, target -> boot(game, uri, name, path, target) },
                    onShowSaves = { game -> onShowSaves(game.presentDisks.map { it.fileName }.toSet()) },
                    onEditPrograms = { game -> editingPrograms = game },
                    onShowList = onShowList,
                    onDismiss = { browser.close() }
                ),
                modifier = modifier
            )
        },
        systemDisk = if (onIigs) SystemDiskRow(
            diskName = emuState.iigsSystemDisk?.name,
            missing = emuState.iigsSystemDiskMissing,
            onChoose = { browser.openToChoose(DiskBrowserViewModel.Purpose.IIGS_SYSTEM_DISK) },
            onClear = emulator::clearIigsSystemDisk
        ) else null,
        choosingFor = if (choosingSystemDisk) "CHOOSE THE IIgs SYSTEM DISK\n\nA GS/OS disk, such as System 6.0.1. " +
            "IIgs games that can't start by themselves start from it." else null,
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
    }
}
