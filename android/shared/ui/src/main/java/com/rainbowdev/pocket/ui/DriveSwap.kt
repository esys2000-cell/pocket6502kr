package com.rainbowdev.pocket.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.PauseReason
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.library.QuickSwap
import com.rainbowdev.pocket.library.QuickSwapDisk
import com.rainbowdev.pocket.library.QuickSwapMenu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A toolbar menu (or a drive's quick swap) is open: the game is paused, so
 * the Full keyboard's keys step aside until it closes. Not saved: menus
 * close on rotation.
 */
@Stable
class ToolbarMenuState(private val emulator: EmulatorViewModel) {
    var isOpen by mutableStateOf(false)
        private set

    fun opened() {
        isOpen = true
        emulator.setPaused(PauseReason.MENU, true)
    }

    /** A menu opened over the running game, which it doesn't pause: the tape deck's, whose tape winds while it shows. */
    fun openedOverRunningGame() {
        isOpen = true
    }

    fun closed() {
        isOpen = false
        emulator.setPaused(PauseReason.MENU, false)
    }
}

@Composable
fun rememberToolbarMenuState(emulator: EmulatorViewModel) = remember(emulator) { ToolbarMenuState(emulator) }

/**
 * Tapping D1 / D2 on the toolbar: the other disks of the disk's folder to
 * swap in (a quick swap), or the disk browser when there's no disk or its
 * folder is gone. The quick swap menu is kept in the ViewModel, so it
 * survives the screen being rebuilt.
 */
@Stable
class DriveSwap(
    private val scope: CoroutineScope,
    private val emulator: EmulatorViewModel,
    private val browser: DiskBrowserViewModel,
    private val menu: ToolbarMenuState
) {
    /** The quick swap menu showing, if any. */
    val quickSwap: QuickSwapMenu? get() = emulator.quickSwap

    /** The disk browser, choosing a disk for [drive]. */
    fun browse(drive: SlotId) {
        emulator.quickSwap = null
        emulator.keyInput.cancelAll()
        browser.open(drive)
    }

    fun tap(drive: SlotId) {
        val drives = emulator.state.value.drives
        val folderPath = drives.driveFolderPaths[drive]
        val root = browser.disks
        if (drives.diskIn(drive) == null || folderPath == null || root == null) {
            browse(drive)
            return
        }
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching { QuickSwap.menuFor(root, folderPath, emulator.slot(drive), emulator.machines.games.naming) }.getOrNull()
            }
            if (found == null) {
                // The disk or its folder is gone: browse for one instead.
                browse(drive)
            } else {
                // The deck's menu leaves the machine running, or the tape couldn't wind while you watch it.
                if (emulator.state.value.tapeDeck?.slot == drive) menu.openedOverRunningGame() else menu.opened()
                emulator.quickSwap = found
            }
        }
    }

    /** A disk picked from the quick swap menu goes into its drive. */
    fun pick(disk: QuickSwapDisk) {
        val drive = quickSwap?.drive ?: return
        emulator.quickSwap = null
        emulator.loadDiskFromUri(disk.uri, disk.name, drive, disk.folderPath)
    }

    fun dismiss() {
        emulator.quickSwap = null
    }
}

@Composable
fun rememberDriveSwap(
    emulator: EmulatorViewModel,
    browser: DiskBrowserViewModel,
    menu: ToolbarMenuState
): DriveSwap {
    val scope = rememberCoroutineScope()
    return remember(emulator, browser, menu) { DriveSwap(scope, emulator, browser, menu) }
}
