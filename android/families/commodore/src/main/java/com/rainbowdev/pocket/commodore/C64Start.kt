package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FamilyStart

/**
 * The C64's START A PROGRAM ([FamilyStart]): drive 8's disk starts [file]
 * (its name as [D64Directory] shows it) rather than its first program.
 * Shared code only carries it: C64 code gets it back typed through [of].
 */
data class C64Start(val file: String, override val title: String) : FamilyStart {
    companion object {
        /** [start] as the C64's: shared code only hands back what the C64's reader built. */
        fun of(start: FamilyStart?): C64Start? = when (start) {
            null -> null
            is C64Start -> start
            else -> throw IllegalArgumentException("Not a C64 start: $start")
        }
    }
}
