package com.rainbowdev.pocket.ui

import android.content.Context
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.input.InputMode
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.saves.GameSaves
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
    showPastePreview: (PastePreview) -> Unit
): ToolbarActions {
    fun releaseHeld() = emulator.keyInput.cancelAll()
    return ToolbarActions(
        system = SystemActions(
            onReset = {
                releaseHeld()
                emulator.bootActions.resetOrBoot()
            },
            onPowerOff = {
                releaseHeld()
                emulator.saveStates.powerOff()
            },
            onSelectSpeed = emulator.machineSettings::selectSpeed,
            onSetFastLoading = emulator.machineSettings::setFastLoading,
            onSetAudioMuted = emulator.machineSettings::setAudioMuted,
            onSelectSpeakerVolume = emulator.machineSettings::selectSpeakerVolume,
            onSelectSoundCardVolume = emulator.machineSettings::selectSoundCardVolume,
            onPlug = emulator.machineSettings::plug,
            onSwitchSoundCard = { on ->
                releaseHeld()
                emulator.bootActions.switchSoundCard(on)
            },
            onShowAudio = emulator::readSoundCard,
            onSelectModel = { model ->
                releaseHeld()
                emulator.bootActions.selectModel(model)
            },
            onShowRoms = { emulator.showRomSetup() }
        ),
        saves = SavesActions(
            onSave = {
                val controls = play.savedControls(gameViewport.gameViewportScale)
                scope.launch {
                    val result = emulator.saveStates.saveGame(controls)
                    context.toast(result.message, long = result is GameSaves.BookmarkResult.Error)
                }
            },
            onLoad = { saveStates.showAll() },
            onSetPicture = {
                // SET AS PICTURE (DISK_BROWSER_DESIGN.md section 7): the
                // screen now becomes the picture of the running game's card:
                // the game last booted, not whatever disk was swapped into D1.
                val disks = diskBrowser.disks
                val shown = emulator.state.value
                val path = shown.runningGame?.bootPath
                    ?: shown.machine.model.bootOrder.firstNotNullOfOrNull { shown.drives.driveFolderPaths[it.id] }
                scope.launch {
                    val message = if (disks == null || path == null) {
                        "This file isn't in your library folder"
                    } else {
                        diskBrowser.library.setPicture(disks, path) { file ->
                            emulator.screen.savePicture(file.path)
                        }
                    }
                    context.toast(message)
                }
            },
            onSetSessionOnStart = emulator.saveStates::setSessionOnStart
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
                val keyboard = emulator.state.value.keyboardNow
                when {
                    text == null -> context.toast("The clipboard has no text to paste.")
                    keyboard == null -> context.toast("Start the machine first, then paste.")
                    else -> showPastePreview(PastePreview(text, keyboard.paste))
                }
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
            onSelectVideoShader = emulator.shaderSettings::select,
            onShaderSettingChange = emulator.shaderSettings::setSettingPercent,
            onResetShaderSettings = emulator.shaderSettings::resetSettings
        ),
        drives = DriveActions(
            onDriveTap = drives::tap,
            onQuickSwapPick = drives::pick,
            onQuickSwapBrowse = drives::browse,
            onQuickSwapDismiss = drives::dismiss,
            onWriteProtect = emulator::setWriteProtect,
            onTapeKey = emulator::pressTapeKey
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
