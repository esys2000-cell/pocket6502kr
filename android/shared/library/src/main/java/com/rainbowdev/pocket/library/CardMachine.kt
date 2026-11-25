package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.core.ModelGroup

/**
 * The machine a card starts on, and why (MEDIA_RECOGNITION_DESIGN.md
 * section 7): the first of the user's MACHINE, the catalog's machine, its
 * disks' recognition. [candidates] are the machines whose drives start all
 * its disks: MACHINE's choices.
 */
sealed interface CardMachine {
    val candidates: List<ModelGroup>

    /** The group BOOT starts it on; null while it's [Unknown]. */
    val group: ModelGroup? get() = null

    /** Every machine but [Unknown]: BOOT starts it on [group]. */
    sealed interface Decided : CardMachine {
        override val group: ModelGroup
    }

    /**
     * Its family told (FAMILY, or the answer when BOOT asked): [group]'s.
     * [auto] is what its files and catalog say, as FAMILY's AUTO shows it.
     */
    data class Chosen(
        override val group: ModelGroup,
        override val candidates: List<ModelGroup>,
        val auto: CardMachine
    ) : Decided

    /** The catalog names its machine. */
    data class Named(override val group: ModelGroup, override val candidates: List<ModelGroup>) : Decided

    /** Its disks were recognised as [group]'s, [certainty] sure. */
    data class Recognized(
        override val group: ModelGroup,
        val certainty: Certainty,
        override val candidates: List<ModelGroup>
    ) : Decided

    /**
     * Its disks haven't been looked at yet: taken as [group], the first
     * family's, until they are (before its page shows, before BOOT:
     * [GameLibrary.machineOf]).
     */
    data class Assumed(override val group: ModelGroup, override val candidates: List<ModelGroup>) : Decided

    /**
     * Nothing told its machines apart (MR-c): UNKNOWN, and BOOT asks which
     * of [tied] (its file's contenders), offering [likely] first.
     */
    data class Unknown(
        override val candidates: List<ModelGroup>,
        val tied: List<ModelGroup>,
        val likely: ModelGroup?
    ) : CardMachine

    /** The families its disks could be for ([candidates]'), in their order. */
    val families: List<ModelFamily> get() = candidates.map { it.family }.distinct()

    /** [on] first, then the other [candidates] of its family: the groups whose models MODEL offers a game of [on]. */
    fun groupsWith(on: ModelGroup): List<ModelGroup> = listOf(on) + candidates.filter { it != on && it.family == on.family }

    /**
     * [on] first, then the other [candidates] of its family that run [on]'s
     * software ([ModelGroup.runs]): where AUTO may start a game of [on] (an
     * Apple II game on the IIgs; never a IIgs game on a IIe).
     */
    fun autoGroupsWith(on: ModelGroup): List<ModelGroup> = listOf(on) + candidates.filter { it != on && it.family == on.family && on in it.runs }

    companion object {
        /**
         * A card's machine from its files' ([machines], the boot disk's
         * first) when neither the user nor the catalog named one: the surest
         * recognition, else unknown, else assumed.
         */
        fun of(machines: List<FileMachine>): CardMachine {
            val candidates = machines.map { it.candidates }.reduceOrNull { all, these -> all.filter { it in these } }
                ?.ifEmpty { machines.first().candidates }.orEmpty()
            machines.filterIsInstance<FileMachine.Known>().maxByOrNull { it.certainty }
                ?.let { return Recognized(it.group, it.certainty, candidates) }
            machines.filterIsInstance<FileMachine.Unknown>().firstOrNull()
                ?.let { return Unknown(candidates, it.tied, it.likely) }
            val assumed = machines.filterIsInstance<FileMachine.NotLooked>().first()
            return Assumed(assumed.assumed, candidates)
        }
    }
}
