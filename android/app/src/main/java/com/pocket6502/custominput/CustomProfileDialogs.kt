package com.pocket6502.custominput

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

/**
 * Shows whichever custom-profile dialog [state] asks for (naming, deleting,
 * discarding edits, copying a built-in, errors).
 *
 * [onDiscard] runs when the player discards unsaved edits, before the editor
 * closes, so the caller can release any keys still held down.
 */
@Composable
fun CustomProfileDialogs(
    state: CustomProfilesUiState,
    viewModel: CustomProfilesViewModel,
    onDiscard: () -> Unit
) {
    val profiles = state.profiles
    fun nameOf(id: String?) = profiles.firstOrNull { it.id == id }?.name

    when (val dialog = state.dialog) {
        CustomProfileDialog.None -> Unit

        is CustomProfileDialog.CopyBuiltIn -> CopyBuiltInDialog(
            profileName = nameOf(dialog.profileId).orEmpty(),
            onCopy = viewModel::copyBuiltInToEdit,
            onDismiss = viewModel::dismissDialog
        )

        is CustomProfileDialog.ConfirmDiscard -> ConfirmDiscardDialog(
            onKeepEditing = viewModel::dismissDialog,
            onDiscard = {
                onDiscard()
                viewModel.discardEditor()
            }
        )

        is CustomProfileDialog.Name -> ProfileNameDialog(
            title = when (dialog.action) {
                ProfileNameAction.NEW -> "NEW PROFILE"
                ProfileNameAction.DUPLICATE -> "DUPLICATE PROFILE"
                ProfileNameAction.RENAME -> "RENAME PROFILE"
                ProfileNameAction.IMPORT -> "IMPORT PROFILE"
            },
            value = dialog.input,
            error = dialog.error,
            existingProfileName = nameOf(dialog.conflictId),
            keyboards = viewModel.keyboards,
            family = dialog.family,
            familyEditable = dialog.familyEditable,
            busy = state.saving || state.loading,
            confirmLabel = if (dialog.action == ProfileNameAction.RENAME) "RENAME" else "OPEN EDITOR",
            onValueChange = viewModel::updateNameInput,
            onFamilyChange = viewModel::updateNameFamily,
            onConfirm = viewModel::confirmName,
            onUseExisting = { viewModel.useNameConflict() },
            onDismiss = viewModel::dismissDialog
        )

        is CustomProfileDialog.ConfirmDelete -> {
            val deleting = profiles.firstOrNull { it.id == dialog.profileId }
            if (deleting != null) {
                ConfirmProfileDeleteDialog(
                    profileName = deleting.name,
                    inUse = deleting.id == state.activeProfileId,
                    busy = state.saving,
                    onConfirm = viewModel::confirmDelete,
                    onDismiss = viewModel::dismissDialog
                )
            }
        }

        is CustomProfileDialog.Error -> ProfileErrorDialog(
            message = dialog.message,
            onDismiss = viewModel::dismissDialog
        )
    }
}

@Composable
private fun ConfirmDiscardDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    Dialog(onDismissRequest = onKeepEditing) {
        Surface(color = Pocket6502Colors.Panel, shape = RoundedCornerShape(8.dp)) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "Discard unsaved custom controls?",
                    color = Color.White,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onKeepEditing) { Text("KEEP EDITING") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onDiscard) { Text("DISCARD") }
                }
            }
        }
    }
}
