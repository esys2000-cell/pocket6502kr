package com.rainbowdev.pocket.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rainbowdev.pocket.controls.ControllerFoundDialog
import com.rainbowdev.pocket.controls.CustomProfileDestination
import com.rainbowdev.pocket.controls.CustomProfileDialogs
import com.rainbowdev.pocket.controls.CustomProfileManager
import com.rainbowdev.pocket.controls.CustomProfilesUiState
import com.rainbowdev.pocket.controls.CustomProfilesViewModel
import com.rainbowdev.pocket.controls.ProfileNameAction
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.components.SlideOverlay
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.library.DiskBrowserViewModel
import com.rainbowdev.pocket.roms.RomSetupOverlay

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
        uri?.let { emulator.romFolderPicked(it.toString()) }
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

    emulator.pastePreview?.let { text ->
        PasteDialog(
            clipboardText = text,
            keyboard = emuState.machine.keyboard,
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
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(1.dp, PocketTheme.colors.Error, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "PROBLEM",
                    color = PocketTheme.colors.Error,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message.replace("\n", "\n\n"),
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    modifier = Modifier
                        .heightIn(max = maxMessageHeight)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text("OK", fontFamily = PocketTheme.fontFamily)
                    }
                }
            }
        }
    }
}
