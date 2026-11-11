package com.rainbowdev.pocket.family

import android.content.Context
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.media.DriveDisplay
import com.rainbowdev.pocket.media.Drives
import com.rainbowdev.pocket.saves.MachineBoot
import kotlinx.coroutines.CoroutineScope

/**
 * The shared owners a family builds its own owners on ([MachineFamily.createOwners]),
 * handed over by the screen's composition root. [startAgain] starts the
 * machine again from its drives: the warnings to show, or null when the
 * ROMs stopped it ([MachineBoot.bootFromDrives]).
 */
class FamilyWiring(
    val context: Context,
    val drives: Drives,
    /** The machine chosen now, running or not. */
    val currentModel: () -> MachineModel,
    val ui: UiFeedback,
    val display: DriveDisplay,
    val machine: MachineController,
    /** Where the family's owners launch their work: the screen's life. */
    val scope: CoroutineScope,
    val startAgain: suspend () -> List<String>?
)

/** A family's own owners, for one screen: its steps before a start, and its parts of the shared screens. */
class FamilyOwners(
    val startSteps: List<StartStep>,
    val screens: FamilyScreens
)
