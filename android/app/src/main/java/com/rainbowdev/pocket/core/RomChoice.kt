package com.rainbowdev.pocket.core

/**
 * One of the ROM alternatives a model can start on: its [RomSpec.choice][com.rainbowdev.pocket.roms.RomSpec.choice]
 * (the IIgs's ROM 01 or 03). A game can need one in particular; with none
 * chosen, the model starts on AUTO's ([RomCatalog.autoChoice][com.rainbowdev.pocket.roms.RomCatalog.autoChoice]).
 */
interface RomChoice {
    /** The alternatives a model needs only one of ("iigs"). */
    val group: String
    /** As the screen shows it ("03"). Also how a choice is saved. */
    val label: String
    /** For "This game runs on …" ("IIgs ROM 03"). */
    val title: String
}
