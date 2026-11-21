package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.core.FamilyStart

/**
 * The Atari's START A PROGRAM ([FamilyStart]): [file] (its name as
 * [AtariDos] lists it) on D1's disk, started as [AtariProgramStart] says,
 * the disk left in D1. Shared code only carries it: Atari code gets it back
 * typed through [of].
 */
data class AtariStart(val file: String, override val title: String) : FamilyStart {
    companion object {
        /** [start] as the Atari's: shared code only hands back what the Atari's reader built. */
        fun of(start: FamilyStart?): AtariStart? = when (start) {
            null -> null
            is AtariStart -> start
            else -> throw IllegalArgumentException("Not an Atari start: $start")
        }
    }
}
