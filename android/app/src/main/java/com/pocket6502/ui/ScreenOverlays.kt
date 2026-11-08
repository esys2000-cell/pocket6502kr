package com.pocket6502.ui

import android.content.Intent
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
import com.pocket6502.BuildConfig
import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleRoms
import com.pocket6502.core.EmulatorUiState
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.custominput.ControllerFoundDialog
import com.pocket6502.custominput.CustomProfileDestination
import com.pocket6502.custominput.CustomProfileDialogs
import com.pocket6502.custominput.CustomProfileManager
import com.pocket6502.custominput.CustomProfilesUiState
import com.pocket6502.custominput.CustomProfilesViewModel
import com.pocket6502.custominput.ProfileNameAction
import com.pocket6502.disk.DiskBrowserViewModel
import com.pocket6502.roms.RomSetupModel
import com.pocket6502.roms.RomSetupOverlay
import com.pocket6502.ui.components.ConfirmDialog
import com.pocket6502.ui.components.SlideOverlay
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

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
    val activity = context as? MainActivity

    SlideOverlay(target = profileUi.destination as? CustomProfileDestination.Manager) { manager ->
        CustomProfileManager(
            profiles = profileUi.profiles,
            builtInIds = profileUi.builtInIds,
            activeProfileId = profileUi.activeProfileId,
            keyboards = profiles.keyboards,
            emulatorFamily = emuState.keyboardFamily,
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
        uri?.let { treeUri ->
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            diskBrowser.setFolder(treeUri)
        }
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
        uri?.let { treeUri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            emulator.importRomFolder(treeUri.toString())
        }
    }
    SlideOverlay(visible = emuState.showRomSetup) {
        RomSetupOverlay(
            models = AppleModel.entries.map { RomSetupModel(it.nativeId, it.label) },
            catalog = AppleRoms.catalog,
            statuses = emuState.romStatuses,
            bundledRomsAvailable = BuildConfig.BUNDLED_ROMS,
            folderLabel = emuState.romFolder?.let { Uri.parse(it).lastPathSegment }?.let { segment ->
                segment.substringAfter(':', segment)
            }?.ifEmpty { null },
            busy = emuState.romSetupBusy,
            message = emuState.romSetupMessage,
            canClose = true,
            onSelectFolder = {
                activity?.markPickerOpening()
                romFolderPicker.launch(null)
            },
            onRescan = {
                val selected = emuState.romFolder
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
        resumeAtOnce = emuState.sessionOffer?.takeIf { it.atOnce && !emuState.showRomSetup }?.session
    )

    emulator.pastePreview?.let { text ->
        PasteDialog(
            clipboardText = text,
            keyboard = emuState.keyboardFamily,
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
    // A IIgs game needs GS/OS: choosing the System disk starts it again with
    // it. One popup at a time: it waits for any OK above.
    val systemDiskQuestion = emuState.iigsSystemDiskQuestion?.takeIf { emuState.errorMsg.isEmpty() }
    systemDiskQuestion?.let { question ->
        ConfirmDialog(
            title = "IIgs SYSTEM DISK",
            message = question,
            confirmLabel = "CHOOSE DISK",
            cancelLabel = "START WITHOUT",
            titleColor = Pocket6502Colors.PhosphorBright,
            onConfirm = {
                emulator.dismissIigsSystemDiskQuestion()
                diskBrowser.openToChoose(DiskBrowserViewModel.Purpose.IIGS_SYSTEM_DISK)
            },
            onDismiss = emulator::dismissIigsSystemDiskQuestion
        )
    }
}

/** A problem to read, with OK (several problems: one paragraph each). */
@Composable
internal fun MessageDialog(message: String, onDismiss: () -> Unit) {
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(1.dp, Pocket6502Colors.Error, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "PROBLEM",
                    color = Pocket6502Colors.Error,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message.replace("\n", "\n\n"),
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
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
                        Text("OK", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}
