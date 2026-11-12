package com.rainbowdev.pocket.core

/**
 * SYS → FAST LOADING, on a model that loads fast ([MachineModel.loadsFast]):
 * which of a game's loads run as fast as the device goes, silent
 * ([Capabilities.fastLoading]). The rest run at the speed chosen.
 * [label] is the menu's.
 */
enum class FastLoading(val label: String) {
    /** None: to hear a loader's music, say. */
    OFF("OFF"),
    /** The game's own, from its start until it has run a while without loading; a level's later isn't. */
    FIRST_LOAD("FIRST LOAD"),
    /** Every one, a level's mid-game too. */
    EVERY_LOAD("EVERY LOAD");

    companion object {
        val DEFAULT = FIRST_LOAD
    }
}
