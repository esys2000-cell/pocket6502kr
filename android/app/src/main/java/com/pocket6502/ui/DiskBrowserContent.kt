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
import com.pocket6502.core.AutoStart
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.GameBoot
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.disk.DiskFormats
import com.pocket6502.disk.DiskLibrary
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.SystemDiskRow
import com.pocket6502.disk.library.GameLibraryPane
import com.pocket6502.disk.library.LibraryActions
import com.pocket6502.disk.library.LibraryGame
import com.pocket6502.disk.library.ProgramsOnDiskScreen
import com.pocket6502.roms.IigsRom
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
        val hd = DiskFormats.HARD_DISKS
        when {
            // Any disk can be the System disk (a GS/OS hard disk image too).
            choosingSystemDisk -> browser.files
            targetDrive == DiskSlotManager.DRIVE_HD -> browser.files.filter { it.extension in hd }
            else -> browser.files.filter { it.extension !in hd }
        }
    }
    DisposableEffect(Unit) { onDispose { browser.released() } }
    val onIigs = emuState.appleModel == AppleModel.IIGS
    // The GS/OS row says MISSING if the chosen disk has gone since.
    LaunchedEffect(onIigs) { if (onIigs) emulator.checkIigsSystemDisk() }
    // PROGRAMS ON DISK covers the whole browser (drive panel too), sliding down
    // from the top like the app's other screens.
    var editingPrograms by remember { mutableStateOf<LibraryGame?>(null) }
    val scope = rememberCoroutineScope()
    fun boot(game: LibraryGame, uri: android.net.Uri, name: String, path: List<String>, start: AutoStart.Target?) {
        // Keep only drives holding disks of this same game.
        val names = game.presentDisks.map { it.fileName }.toSet()
        val keep = buildSet {
            if (emuState.currentDiskPath in names) add(DiskSlotManager.DRIVE_1)
            if (emuState.currentDisk2Path in names) add(DiskSlotManager.DRIVE_2)
            if (emuState.currentHdPath in names) add(DiskSlotManager.DRIVE_HD)
        }
        scope.launch {
            // A card the catalog doesn't know may be a IIgs game (IigsDisk):
            // usually already checked when its page opened.
            val iigs = browser.library.iigsGame(game)
            emulator.bootDisk(GameBoot(
                uri = uri.toString(), name = name, folderPath = path.joinToString("/"),
                hardDisk = game.isHardDisk, keepDrives = keep,
                title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet(),
                isIIgsGame = iigs, autoStart = start, iigsRom = game.iigsRomFor(name)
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
        currentDiskPath = emuState.currentDiskPath,
        currentDisk2Path = emuState.currentDisk2Path,
        currentHdPath = emuState.currentHdPath,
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
                currentDiskPath = emuState.currentDiskPath,
                currentDisk2Path = emuState.currentDisk2Path,
                currentHdPath = emuState.currentHdPath,
                machineRunning = emuState.emuRunning,
                runningGame = emuState.runningGame,
                iigsRoms = remember(emuState.romStatuses) { IigsRom.availableIn(emuState.romStatuses) },
                actions = LibraryActions(
                    onOpenSubfolder = { sub -> browser.openSubfolder(sub.name, sub.documentId) },
                    onBack = { browser.goBack() },
                    onInsert = { uri, name, path, drive ->
                        emulator.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                    },
                    onEject = { drive -> emulator.ejectDrive(drive) },
                    onBoot = { game, uri, name, path -> boot(game, uri, name, path, null) },
                    // The original Apple II's ROM waits at the monitor: no START A PROGRAM there.
                    // Apple II games start on the II / IIe (AppleModel.forGame), even from the IIgs.
                    onStartProgram = if (emuState.appleIIModel == AppleModel.II) null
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
