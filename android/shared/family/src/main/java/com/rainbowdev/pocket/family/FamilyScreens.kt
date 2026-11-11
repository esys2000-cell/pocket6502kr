package com.rainbowdev.pocket.family

import androidx.compose.runtime.Composable
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.media.DiskChooser

/**
 * A family's own parts of the shared screens, at named places
 * (SHARED_MODULES_DESIGN.md 4.10, 4.11). Each reads its family owner's
 * state itself, so the shared screens pass nothing they'd have to read or cast.
 */
interface FamilyScreens {
    /** Rows under the disk library's drives, for [model]. */
    @Composable
    fun DriveRows(model: MachineModel, disks: DiskChooser)

    /** Its dialogs over the game; shown while no shared message is. */
    @Composable
    fun Dialogs(disks: DiskChooser)

    /** One of its dialogs is up: the game pauses and hints wait meanwhile. */
    @Composable
    fun dialogShowing(): Boolean
}
