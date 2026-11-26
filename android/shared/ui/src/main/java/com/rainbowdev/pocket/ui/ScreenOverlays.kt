package com.rainbowdev.pocket.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.rainbowdev.pocket.controls.ControllerFoundDialog
import com.rainbowdev.pocket.controls.CustomProfileDestination
import com.rainbowdev.pocket.controls.CustomProfileDialogs
import com.rainbowdev.pocket.controls.CustomProfileManager
import com.rainbowdev.pocket.controls.CustomProfilesUiState
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.controls.ProfileNameAction
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.components.NoticeDialog
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.roms.RomSetupOverlay
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.theme.PocketTheme

/**
 * The screens and dialogs opened over the game: profiles, the disk
 * library, ROM setup, About, save states, the paste preview and errors.
 * Drawn after the game area, so each covers it (Full keyboard included).
 */
@Composable
internal fun ScreenOverlays(
    emulator: EmulatorViewModel,
    emuState: EmulatorUiState,
    play: PlayInput,
    profiles: CustomProfilesViewModel,
    profileUi: CustomProfilesUiState,
    profileTransfer: ProfileTransfer,
    diskBrowser: DiskBrowserViewModel,
    saveStates: SaveStatesState,
    aboutVisible: Boolean,
    onCloseAbout: () -> Unit
) {
    val context = LocalContext.current
    // A system picker hides the app; that isn't the user leaving (no session save).
    val activity = context as? PocketActivity

    SlideOverlay(target = profileUi.destination as? CustomProfileDestination.Manager) { manager ->
        CustomProfileManager(
            profiles = profileUi.profiles,
            builtInIds = profileUi.builtInIds,
            activeProfileId = profileUi.activeProfileId,
            keyboards = profiles.keyboards,
            emulatorFamily = emuState.machine.keyboard,
            loading = profileUi.loading,
            manager = manager,
            onUse = play::play,
            onEdit = play::edit,
            onNew = { profiles.beginNameAction(ProfileNameAction.NEW) },
            onDuplicate = { profile ->
                profiles.beginNameAction(ProfileNameAction.DUPLICATE, sourceId = profile.id)
            },
            onRename = { profile ->
                profiles.beginNameAction(ProfileNameAction.RENAME, sourceId = profile.id)
            },
            onDelete = { profile -> profiles.requestDelete(profile.id) },
            onShare = { profile -> profileTransfer.share(profile, profileUi.family) },
            onImport = {
                activity?.markPickerOpening()
                profileTransfer.pickFileToImport()
            },
            onDismiss = profiles::dismissManager,
            onFamilySelect = profiles::selectManagerFamily,
            onSelect = profiles::selectManagerProfile,
            onFindChange = profiles::updateManagerFind
        )
    }

    if (emulator.controllerPrompt.showing) {
        ControllerFoundDialog(
            controllerName = emulator.controllerInput.connected.lastOrNull()?.name,
            onAnswer = play::answerControllerFound
        )
    }
    // Custom-profile dialogs (naming, deleting, discarding edits, errors)
    CustomProfileDialogs(
        state = profileUi,
        viewModel = profiles,
        onDiscard = { emulator.keyInput.cancelAll() }
    )

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let(diskBrowser::folderPicked)
    }
    SlideOverlay(visible = diskBrowser.visible) {
        DiskBrowserContent(
            browser = diskBrowser,
            emulator = emulator,
            emuState = emuState,
            onSetFolder = {
                activity?.markPickerOpening()
                folderPicker.launch(null)
            },
            onShowSaves = saveStates::showFor
        )
    }

    val romFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) emulator.romFolderPicked(uri.toString()) else emulator.romFolderPickCancelled()
    }
    // GET needs leave to save in the ROM folder: said first, then the picker opens when the player taps for it.
    val waitingForFolder = emuState.roms.waitingForFolder
    if (waitingForFolder.isNotEmpty()) {
        ConfirmDialog(
            title = "ALLOW SAVING IN YOUR ROM FOLDER",
            message = "To save ${waitingForFolder.joinToString(" and ")} in your ROM folder, choose the folder again. " +
                "Android then lets the app save there. You only do this once.",
            confirmLabel = "CHOOSE FOLDER",
            titleColor = PocketTheme.colors.Phosphor,
            onConfirm = {
                activity?.markPickerOpening()
                romFolderPicker.launch(null)
            },
            onDismiss = emulator::romFolderPickCancelled
        )
    }
    SlideOverlay(visible = emuState.roms.showSetup) {
        RomSetupOverlay(
            models = emulator.models.all,
            catalog = emulator.machines.roms,
            statuses = emuState.roms.statuses,
            bundledRomsAvailable = LocalAppConfig.current.bundledRoms,
            folderLabel = emuState.roms.folder?.let { Uri.parse(it).lastPathSegment }?.let { segment ->
                segment.substringAfter(':', segment)
            }?.ifEmpty { null },
            busy = emuState.roms.busy,
            message = emuState.roms.message,
            canClose = true,
            canGet = emuState.roms.canGet,
            fetching = emuState.roms.fetching,
            missing = emuState.roms.missing,
            onGetMissing = emulator::getMissingRoms,
            onGet = emulator::getRom,
            onSelectFolder = {
                activity?.markPickerOpening()
                romFolderPicker.launch(null)
            },
            onRescan = {
                val selected = emuState.roms.folder
                if (selected == null) {
                    emulator.showRomSetup("Select a ROM folder first.")
                } else {
                    emulator.importRomFolder(selected)
                }
            },
            onClose = { emulator.dismissRomSetup() }
        )
    }

    SlideOverlay(visible = aboutVisible) {
        AboutOverlay(onClose = onCloseAbout)
    }

    // Save states, resuming the last session at once (not over ROM setup:
    // that comes first) and their questions.
    SaveStatesOverlays(
        state = saveStates,
        emulator = emulator,
        resumeAtOnce = emuState.session.offer?.takeIf { it.atOnce && !emuState.roms.showSetup }?.session
    )

    emulator.pastePreview?.let { preview ->
        PasteDialog(
            clipboardText = preview.text,
            encoder = preview.encoder,
            onPaste = { prepared ->
                emulator.pastePreview = null
                if (!emulator.startPaste(prepared)) {
                    context.toast("Start the machine first, then paste.")
                }
            },
            onDismiss = { emulator.pastePreview = null }
        )
    }

    // Errors and warnings: an OK dialog instead of a line over the game, so
    // long disk names wrap cleanly and the message goes away when read.
    if (emuState.errorMsg.isNotEmpty() && saveStates.pendingRollback == null) {
        MessageDialog(message = emuState.errorMsg, onDismiss = emulator::dismissError)
    }
    // One popup at a time: the family's wait for any OK above.
    if (emuState.errorMsg.isEmpty()) emulator.familyScreens.Dialogs(diskBrowser::openToChoose)
}

/** A problem to read, with OK (several problems: one paragraph each). */
@Composable
internal fun MessageDialog(message: String, onDismiss: () -> Unit) {
    NoticeDialog(title = "PROBLEM", message = message.replace("\n", "\n\n"), onDismiss = onDismiss)
}
