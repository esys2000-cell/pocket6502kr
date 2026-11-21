package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.RomChoice

/**
 * What a game's ROM choice comes to: the ROM BOOT starts it on ([rom]),
 * and why. Shown on the game's page (a [missing] one as a notice) and
 * under the ROM drum.
 */
sealed interface RomNote {
    /** The ROM BOOT starts the game on, or would if it were there. */
    val rom: RomChoice
    /** Not in the ROM folder: BOOT stops and opens SYS → ROMS. */
    val missing: Boolean
    /** Nothing chosen (AUTO). */
    val auto: Boolean get() = this !is Chosen

    /** The one chosen on the game's page. */
    data class Chosen(override val rom: RomChoice, override val missing: Boolean) : RomNote

    /** AUTO: the one the boot disk's release only runs on (the catalog's). */
    data class Needed(override val rom: RomChoice, override val missing: Boolean) : RomNote

    /** AUTO: the first of the choices that's there. */
    data class First(override val rom: RomChoice) : RomNote {
        override val missing get() = false
    }

    companion object {
        /**
         * The note for a game of [choices] (in AUTO's order) with [chosen]
         * on its page, whose boot disk [needs] one (null: any),
         * when [available] are there. Null when it has no choices, or is on
         * AUTO with none of them there.
         */
        fun of(choices: List<RomChoice>, chosen: GameChoice<RomChoice>, needs: RomChoice?, available: Set<RomChoice>): RomNote? =
            when {
                choices.isEmpty() -> null
                chosen is GameChoice.Own -> Chosen(chosen.value, missing = chosen.value !in available)
                needs != null -> Needed(needs, missing = needs !in available)
                else -> choices.firstOrNull { it in available }?.let(::First)
            }
    }
}
