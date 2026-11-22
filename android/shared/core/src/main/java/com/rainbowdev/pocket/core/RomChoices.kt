package com.rainbowdev.pocket.core

/**
 * The ROMs a game can be started on: those its machine chooses between
 * (the IIgs's ROM 01 and 03; Atari's own OS or the AltirraOS built into
 * the engine). The ROM catalog knows them; the library asks.
 */
interface RomChoices {
    /** [group]'s alternatives, in AUTO's order; empty when it has none. */
    fun choicesFor(group: ModelGroup): List<RomChoice>

    /**
     * The files in the ROM folder that give [model] [choice], any one of
     * them enough ("ATARIXL.ROM", "ATARIXE.ROM"); empty for a choice built
     * into its engine, which is always there.
     */
    fun filesOf(choice: RomChoice, model: MachineModel): List<String>

    /** [group]'s choice with [label] (as the catalog and edits keep it); null for none, or one this version doesn't know. */
    fun choice(group: ModelGroup, label: String?): RomChoice? =
        label?.let { choicesFor(group).firstOrNull { choice -> choice.label == it } }
}
