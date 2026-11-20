package com.rainbowdev.pocket.core

/**
 * The ROMs a game can be started on: those its machine chooses between
 * (the IIgs's ROM 01 and 03). The ROM catalog knows them; the library asks.
 */
interface RomChoices {
    /** [group]'s alternatives, in AUTO's order; empty when it has none. */
    fun choicesFor(group: ModelGroup): List<RomChoice>

    /** [choice]'s file in the ROM folder (one of a group's [choicesFor]). */
    fun fileOf(choice: RomChoice): String

    /** [group]'s choice with [label] (as the catalog and edits keep it); null for none, or one this version doesn't know. */
    fun choice(group: ModelGroup, label: String?): RomChoice? =
        label?.let { choicesFor(group).firstOrNull { choice -> choice.label == it } }
}
