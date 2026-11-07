package com.pocket6502.ui

import android.content.Context
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.GameSaves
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
            onSelectSpeed = emulator.machineSettings::selectSpeed,
            onSetAudioMuted = emulator.machineSettings::setAudioMuted,
            onSelectSpeakerVolume = emulator.machineSettings::selectSpeakerVolume,
            onSelectMockingboardVolume = emulator.machineSettings::selectMockingboardVolume,
            onSetMockingboard = { on ->
                releaseHeld()
                emulator.setMockingboard(on)
            },
            onShowAudio = emulator::readMockingboard,
            onSelectModel = { modelId ->
                releaseHeld()
                emulator.selectAppleModel(modelId)
            },
            onShowRoms = { emulator.showRomSetup() }
        ),
        game = GameActions(
            onSave = {
                val controls = play.savedControls(gameViewport.gameViewportScale)
                scope.launch {
                    val result = emulator.bookmarkCurrentGame(controls)
                    context.toast(result.message, long = result is GameSaves.BookmarkResult.Error)
                }
            },
            onLoad = { saveStates.showAll() },
            onSetPicture = {
                // SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): the
                // screen now becomes the picture of the running game's card:
                // the game last booted, not whatever disk was swapped into D1.
                val tree = diskBrowser.folderUri
                val drives = emulator.state.value
                val path = drives.runningGame?.bootPath
                    ?: drives.driveFolderPaths[DiskSlotManager.DRIVE_1]
                    ?: drives.driveFolderPaths[DiskSlotManager.DRIVE_HD]
                scope.launch {
                    val message = if (tree == null || path == null) {
                        "This disk isn't in your disk folder"
                    } else {
                        diskBrowser.library.setPicture(tree, path) { file ->
                            emulator.screen.savePicture(file.path)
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
            onSetHapticsEnabled = emulator.haptics::setEnabled,
            onSetHapticStrength = emulator.haptics::setStrength,
            onSetHapticLength = emulator.haptics::setLength,
            onTestHaptic = emulator.haptics::test
        ),
        view = ViewActions(
            onViewportToggle = { gameViewport.gameViewportUnlocked = !gameViewport.gameViewportUnlocked },
            onViewportMax = { gameViewport.gameViewportScale = 1f },
            onSelectVideoMode = emulator.machineSettings::selectVideoMode,
            onSetShowBorder = emulator.machineSettings::setShowBorder,
            onSelectVideoShader = emulator.machineSettings::selectVideoShader,
            onShaderSettingChange = emulator.machineSettings::setShaderSettingPercent,
            onResetShaderSettings = emulator.machineSettings::resetShaderSettings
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
