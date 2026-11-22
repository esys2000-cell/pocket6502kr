package com.pocket6502.apple.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.core.SystemDiskScreen
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.library.DriveStatusRow
import com.rainbowdev.pocket.media.DiskChoice
import com.rainbowdev.pocket.media.DiskChooser
import com.rainbowdev.pocket.family.FamilyScreens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Apple's parts of the shared screens: the IIgs System disk's GS/OS row
 * under the drives, and the question a game asks when it needs GS/OS
 * ([SystemDiskScreen], IIGS_DESIGN.md section 7). A disk chosen is taken on
 * [scope] as one machine operation ([MachineController.exclusive]): it may
 * start the game again after the browser has closed.
 */
class AppleScreens(
    private val systemDisk: SystemDiskScreen,
    private val machine: MachineController,
    private val scope: CoroutineScope
) : FamilyScreens {

    private val chooseSystemDisk = DiskChoice(
        prompt = "CHOOSE THE IIgs SYSTEM DISK\n\nA GS/OS disk, such as System 6.0.1. " +
            "It's used to start IIgs games that can't start on their own."
    ) { uri, name, folderPath ->
        scope.launch { machine.exclusive { systemDisk.choose(uri.toString(), name, folderPath) } }
    }

    @Composable
    override fun DriveRows(model: MachineModel, disks: DiskChooser) {
        if (model != AppleModel.IIGS) return
        val state by systemDisk.state.collectAsState()
        // MISSING if the chosen disk has gone since.
        LaunchedEffect(Unit) { systemDisk.checkStillThere() }
        Spacer(modifier = Modifier.height(8.dp))
        DriveStatusRow(
            label = "GS/OS",
            diskName = state.disk?.name?.let { if (state.missing) "$it (missing)" else it },
            isActive = false,
            onTap = { disks.choose(chooseSystemDisk) },
            emptyLabel = "tap to choose",
            onEject = systemDisk::clear
        )
    }

    @Composable
    override fun Dialogs(disks: DiskChooser) {
        // Choosing the System disk starts the game again with it.
        val question = systemDisk.state.collectAsState().value.question ?: return
        ConfirmDialog(
            title = "IIgs SYSTEM DISK",
            message = question,
            confirmLabel = "CHOOSE DISK",
            cancelLabel = "START WITHOUT",
            titleColor = PocketTheme.colors.PhosphorBright,
            onConfirm = {
                systemDisk.dismissQuestion()
                disks.choose(chooseSystemDisk)
            },
            onDismiss = systemDisk::dismissQuestion
        )
    }

    @Composable
    override fun dialogShowing(): Boolean = systemDisk.state.collectAsState().value.question != null
}
