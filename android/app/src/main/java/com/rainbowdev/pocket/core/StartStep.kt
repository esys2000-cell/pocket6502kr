package com.rainbowdev.pocket.core

/**
 * Work a family does before one of its machines powers on from the drives,
 * with no machine running (the IIgs System disk, START A PROGRAM's disk).
 * Before such a start, each step that [appliesTo] the model runs, in order.
 */
interface StartStep {
    /** It's for [model]. */
    fun appliesTo(model: MachineModel): Boolean

    /**
     * Readies the drives and [familyStart] for [model]: what to show in the
     * OK dialog, and the family's start to run (the same, or made ready).
     */
    suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?): Prepared

    class Prepared(val familyStart: FamilyStart?, val warnings: List<String> = emptyList())
}

/**
 * A [StartStep] that decides which slot its models' game is in (it may
 * move the game there). At most one applies to a model; for the others the
 * game is in the floppy slot that boots.
 */
interface GameSlotStep : StartStep {
    fun gameSlot(model: MachineModel): SlotId
}
