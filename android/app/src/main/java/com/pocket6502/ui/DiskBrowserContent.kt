package com.pocket6502.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.disk.DiskLibrary
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.disk.library.GameLibraryPane
import com.pocket6502.disk.library.LibraryActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The disk browser's content: the plain list and the game grid, wired to
 * [browser] (what's shown) and [emulator] (putting disks in, BOOT).
 * [saveGame] saves a state with the current controls first, when BOOT asks to.
 * BOOT runs in [scope] (the screen's), so closing the browser mid-save
 * doesn't cancel it.
 */
@Composable
fun DiskBrowserContent(
    browser: DiskBrowserViewModel,
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    scope: CoroutineScope,
    onSetFolder: () -> Unit,
    saveGame: suspend () -> EmulatorViewModel.BookmarkResult,
    onShowSaves: (diskNames: Set<String>) -> Unit
) {
    val context = LocalContext.current
    val targetDrive = browser.targetDrive
    val filteredFiles = remember(browser.files, targetDrive) {
        val hd = DiskSlotManager.HD_EXTENSIONS
        if (targetDrive == DiskSlotManager.DRIVE_HD) browser.files.filter { it.extension in hd }
        else browser.files.filter { it.extension !in hd }
    }
    DisposableEffect(Unit) { onDispose { browser.released() } }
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
            emulator.loadDiskFromUri(doc.uri, doc.name, targetDrive, browser.pathOf(doc.name))
        },
        onNavigateInto = { folder -> browser.openSubfolder(folder.name, folder.documentId) },
        onNavigateBack = { browser.goBack() },
        onEjectDrive = { drive -> emulator.ejectDrive(drive) },
        onSetFolder = onSetFolder,
        onRefreshFolder = { browser.downloadsAdded() },
        onDismiss = { browser.close() },
        gameGrid = { modifier, onShowList ->
            GameLibraryPane(
                library = browser.library,
                canGoBack = browser.canGoBack,
                currentDiskPath = emuState.currentDiskPath,
                currentDisk2Path = emuState.currentDisk2Path,
                currentHdPath = emuState.currentHdPath,
                machineRunning = emuState.emuRunning,
                runningGame = emuState.runningGame,
                targetDrive = targetDrive,
                actions = LibraryActions(
                    onOpenSubfolder = { sub -> browser.openSubfolder(sub.name, sub.documentId) },
                    onBack = { browser.goBack() },
                    onInsert = { uri, name, path, drive ->
                        emulator.loadDiskFromUri(uri, name, drive, path.joinToString("/"))
                    },
                    onEject = { drive -> emulator.ejectDrive(drive) },
                    onBoot = { game, uri, name, path, saveFirst ->
                        scope.launch {
                            if (saveFirst) {
                                val result = saveGame()
                                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                                if (result is EmulatorViewModel.BookmarkResult.Error) return@launch
                            }
                            // Keep only drives holding disks of this same game.
                            val names = game.presentDisks.map { it.fileName }.toSet()
                            val keep = buildSet {
                                if (emuState.currentDiskPath in names) add(DiskSlotManager.DRIVE_1)
                                if (emuState.currentDisk2Path in names) add(DiskSlotManager.DRIVE_2)
                                if (emuState.currentHdPath in names) add(DiskSlotManager.DRIVE_HD)
                            }
                            emulator.bootDisk(
                                uri, name, path.joinToString("/"), game.isHardDisk, keep,
                                title = game.fullTitle, gameDisks = game.disks.map { it.fileName }.toSet()
                            )
                            browser.close()
                        }
                    },
                    onShowSaves = { game -> onShowSaves(game.presentDisks.map { it.fileName }.toSet()) },
                    onShowList = onShowList,
                    onDismiss = { browser.close() }
                ),
                modifier = modifier
            )
        }
    )
}
