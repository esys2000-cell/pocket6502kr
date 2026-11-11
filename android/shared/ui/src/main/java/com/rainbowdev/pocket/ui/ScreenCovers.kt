package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.design.hints.HintLayer
import com.rainbowdev.pocket.family.FamilyScreens

/**
 * What is open over the game right now. It decides two things: whether the
 * game pauses for it ([pausesGame]), and which screen hints are for
 * ([hintFront], HINTS_DESIGN.md).
 */
data class ScreenCovers(
    /** A toolbar menu is open (it pauses the game by itself, PauseReason.MENU). */
    val toolbarMenu: Boolean = false,
    /** A drive's quick swap menu is showing. */
    val quickSwap: Boolean = false,
    /** A profile screen or one of its dialogs is up (CustomProfilesUiState.shouldPauseEmulator). */
    val profileScreens: Boolean = false,
    val profileManager: Boolean = false,
    val profileEditor: Boolean = false,
    val diskLibrary: Boolean = false,
    val romSetup: Boolean = false,
    val romSetupBusy: Boolean = false,
    val about: Boolean = false,
    val saveStates: Boolean = false,
    /** A save state is being checked or loaded. */
    val saveStatesBusy: Boolean = false,
    val error: Boolean = false,
    /** The PASTE preview dialog. */
    val pastePreview: Boolean = false,
    /** "Controller found, use it?" */
    val controllerPrompt: Boolean = false,
    /** One of the family's own dialogs ([FamilyScreens.dialogShowing]): a IIgs game asks for the System disk. */
    val familyDialog: Boolean = false,
    /** The picture is being resized with two fingers. */
    val resizingViewport: Boolean = false
) {
    /** The game waits while one of these is up (PauseReason.UI). */
    val pausesGame: Boolean
        get() = profileScreens || diskLibrary || romSetup || about || saveStatesBusy ||
            resizingViewport || error || pastePreview || controllerPrompt || familyDialog

    /**
     * The screen in front, for HintController's rules; null while something
     * covers it (a popup with its own hint host makes it DIALOG by itself).
     */
    val hintFront: HintLayer?
        get() = when {
            toolbarMenu || romSetupBusy || about || saveStatesBusy || error ||
                controllerPrompt || familyDialog || quickSwap || profileManager -> null
            romSetup -> HintLayer.ROM_SETUP
            saveStates -> HintLayer.SAVE_STATES
            diskLibrary -> HintLayer.LIBRARY
            profileEditor -> HintLayer.EDITOR
            else -> HintLayer.GAME
        }
}
