package com.pocket6502.core

/**
 * Work a family does before one of its machines powers on, with no machine
 * running (the IIgs System disk). [MachineBoot] runs every step before
 * every start from the drives; a step decides for itself whether [model]
 * is its.
 */
interface StartStep {
    /** Readies the drives for [model]. Returns what to show in the OK dialog. */
    suspend fun beforeStart(model: MachineModel): List<String>

    /** The slot [model]'s game is in, when this step decides it (it may have moved it); null for a model that isn't its. */
    fun gameSlot(model: MachineModel): SlotId?
}
