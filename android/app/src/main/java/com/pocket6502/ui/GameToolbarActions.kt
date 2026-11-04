package com.pocket6502.ui

import android.content.Context
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.InputMode
import com.pocket6502.custominput.CustomProfilesViewModel
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.ui.components.DriveActions
import com.pocket6502.ui.components.GameActions
import com.pocket6502.ui.components.HelpActions
import com.pocket6502.ui.components.InputActions
import com.pocket6502.ui.components.SystemActions
import com.pocket6502.ui.components.ToolbarActions
import com.pocket6502.ui.components.ViewActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What each toolbar button and menu item does on the game screen. Anything
 * that changes the machine or the input lets go of held keys first.
 */
internal fun gameToolbarActions(
    context: Context,
    scope: CoroutineScope,
    emulator: EmulatorViewModel,
    play: PlayInput,
    profiles: CustomProfilesViewModel,
    gameViewport: GameViewportState,
    saveStates: SaveStatesState,
    diskBrowser: DiskBrowserViewModel,
    drives: DriveSwap,
    menu: ToolbarMenuState,
    showAbout: () -> Unit,
    showPastePreview: (String) -> Unit
): ToolbarActions {
    fun releaseHeld() = emulator.keyInput.cancelAll()
    return ToolbarActions(
        system = SystemActions(
            onReset = {
                releaseHeld()
                emulator.resetOrBoot()
            },
            onPowerOff = {
                releaseHeld()
                emulator.powerOff()
            },
            onSelectSpeed = emulator::selectSpeed,
            onSetAudioMuted = emulator::setAudioMuted,
            onSelectSpeakerVolume = emulator::selectSpeakerVolume,
            onSelectMockingboardVolume = emulator::selectMockingboardVolume,
            onSelectModel = { modelId ->
                releaseHeld()
                emulator.selectAppleModel(modelId)
            },
            onShowRoms = { emulator.showRomSetup() },
            onChooseIigsSystemDisk = {
                releaseHeld()
                diskBrowser.openToChoose(DiskBrowserViewModel.Purpose.IIGS_SYSTEM_DISK)
            },
            onClearIigsSystemDisk = emulator::clearIigsSystemDisk,
            onCheckIigsSystemDisk = emulator::checkIigsSystemDisk
        ),
        game = GameActions(
            onSave = {
                val controls = play.savedControls(gameViewport.gameViewportScale)
                scope.launch {
                    val result = emulator.bookmarkCurrentGame(controls)
                    context.toast(result.message, long = result is EmulatorViewModel.BookmarkResult.Error)
                }
            },
            onLoad = { saveStates.showAll() },
            onSetPicture = {
                // SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): the
                // screen now becomes the picture of the running game's card:
                // the game last booted, not whatever disk was swapped into D1.
                val tree = diskBrowser.folderUri
                val slots = emulator.diskSlots
                val path = emulator.state.value.runningGame?.bootPath
                    ?: slots.folderPath(DiskSlotManager.DRIVE_1)
                    ?: slots.folderPath(DiskSlotManager.DRIVE_HD)
                scope.launch {
                    val message = if (tree == null || path == null) {
                        "This disk isn't in your disk folder"
                    } else {
                        diskBrowser.library.setPicture(tree, path) { file ->
                            emulator.saveScreenPicture(file.path)
                        }
                    }
                    context.toast(message)
                }
            },
            onSetSessionOnStart = emulator::setSessionOnStart
        ),
        input = InputActions(
            onSplit = play::chooseSplit,
            onFull = play::chooseFull,
            onToggleFull = play::keyboardButton,
            onController = play::useController,
            onTouchscreen = play::useTouchscreen,
            onWords = play::chooseWords,
            onProfiles = {
                releaseHeld()
                profiles.openManager()
            },
            onPaste = {
                val text = context.clipboardText()
                if (text == null) context.toast("The clipboard has no text to paste.") else showPastePreview(text)
            },
            onSetHapticsEnabled = emulator::setHapticsEnabled,
            onSetHapticStrength = emulator::setHapticStrength,
            onSetHapticLength = emulator::setHapticLength,
            onTestHaptic = emulator::testHaptic
        ),
        view = ViewActions(
            onViewportToggle = { gameViewport.gameViewportUnlocked = !gameViewport.gameViewportUnlocked },
            onViewportMax = { gameViewport.gameViewportScale = 1f },
            onSelectVideoMode = emulator::selectVideoMode,
            onSelectVideoShader = emulator::selectVideoShader,
            onShaderSettingChange = emulator::setShaderSettingPercent,
            onResetShaderSettings = emulator::resetShaderSettings
        ),
        drives = DriveActions(
            onDriveTap = drives::tap,
            onQuickSwapPick = drives::pick,
            onQuickSwapBrowse = drives::browse,
            onQuickSwapDismiss = drives::dismiss,
            onWriteProtect = emulator::setWriteProtect
        ),
        onDiskLibrary = {
            releaseHeld()
            diskBrowser.open()
        },
        help = HelpActions(
            onAbout = showAbout,
            onSetHintsEnabled = emulator.hints::switchOn,
            onResetHints = {
                emulator.hints.resetSeen()
                context.toast("Hints will show again")
            }
        ),
        onMenuOpen = {
            // The Full keyboard's keys go away: let go of anything held first.
            if (play.mode == InputMode.FULL_KEYBOARD) releaseHeld()
            menu.opened()
        },
        onMenuClose = menu::closed
    )
}
