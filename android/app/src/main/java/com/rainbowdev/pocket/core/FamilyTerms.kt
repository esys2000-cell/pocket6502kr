package com.rainbowdev.pocket.core

/**
 * How the shared texts name a family's machine, in the family's words: the
 * hints, notices and dialogs every family has. A text about only one
 * family's machine is that family's ([com.rainbowdev.pocket.design.hints.HintCatalog.FAMILY_WRITTEN]).
 */
class FamilyTerms(
    /** The machine, short: "Keys go straight to the Apple". */
    val machine: String,
    /** The machine in full, where all of its models are meant: "NO APPLE II EQUIVALENT". */
    val machineInFull: String
) {
    /** Where the game shows: "Pinch the Apple's screen". */
    val screen: String get() = "the $machine's screen"
}
