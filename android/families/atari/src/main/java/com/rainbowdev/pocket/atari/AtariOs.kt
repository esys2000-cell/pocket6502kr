package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.RomChoice

/**
 * The OS an Atari game starts on, chosen on its page ([AtariRoms]): Atari's
 * own, any of its model's revisions in the ROM folder, or the AltirraOS
 * built into the core. AUTO is Atari's when it's there, as the core's own
 * `auto` chooses.
 */
enum class AtariOs(override val label: String, override val title: String) : RomChoice {
    ATARI("ATARI", "Atari's own OS"),
    ALTIRRA("ALTIRRAOS", "AltirraOS, built in");

    override val group: String get() = "atari_os"
}
