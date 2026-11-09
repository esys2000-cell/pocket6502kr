package com.rainbowdev.pocket.core

/**
 * How the shared texts name a machine ([MachineModel.terms]): the hints,
 * notices and dialogs every machine has, in the words of the one chosen
 * now. A text about only one family's machine is that family's.
 * Models named alike share one, so they compare by value.
 */
data class MachineTerms(
    /** The machine, short: "Keys go straight to the Apple". */
    val machine: String,
    /** The machine in full, where all of its models are meant: "NO APPLE II EQUIVALENT". */
    val machineInFull: String
) {
    /** Where the game shows: "Pinch the Apple's screen". */
    val screen: String get() = "the $machine's screen"
}
