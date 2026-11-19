package com.rainbowdev.pocket.controls

import androidx.compose.runtime.Composable
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.theme.PocketTheme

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
            notice = dialog.notices.text(dialog.family.title),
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
    ConfirmDialog(
        title = "UNSAVED CHANGES",
        message = "Discard unsaved custom controls?",
        titleColor = PocketTheme.colors.PhosphorBright,
        cancelLabel = "KEEP EDITING",
        confirmLabel = "DISCARD",
        onConfirm = onDiscard,
        onDismiss = onKeepEditing
    )
}
