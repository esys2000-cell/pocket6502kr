package com.rainbowdev.pocket.family

import androidx.compose.runtime.Composable
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.media.DiskChooser

/** The screens of a family with no parts of its own in the shared screens: no rows, no dialogs. */
object NoFamilyScreens : FamilyScreens {
    @Composable
    override fun DriveRows(model: MachineModel, disks: DiskChooser) = Unit

    @Composable
    override fun Dialogs(disks: DiskChooser) = Unit

    @Composable
    override fun dialogShowing(): Boolean = false
}
