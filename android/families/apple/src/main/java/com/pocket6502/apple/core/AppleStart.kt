package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.FamilyStart

/**
 * The Apple's own start ([FamilyStart]): START A PROGRAM. The Apple's
 * screens build [Requested]; [AppleProgramStartStep] makes it [Ready]
 * before the machine powers on. Shared code only carries it: Apple code
 * gets it back typed through [of].
 */
sealed interface AppleStart : FamilyStart {
    /** The file to start. */
    val target: AutoStart.Target
    override val title: String get() = target.title

    /** What START A PROGRAM asked for. */
    data class Requested(override val target: AutoStart.Target) : AppleStart

    /** Ready to start: by DOS, or (a binary file on a loader disk) [withoutDos] loaded and run. */
    class Ready(override val target: AutoStart.Target, val withoutDos: DiskDirectory.BinaryFile?) : AppleStart

    companion object {
        /** [start] as the Apple's: shared code only hands back what the Apple's screens built. */
        fun of(start: FamilyStart?): AppleStart? = when (start) {
            null -> null
            is AppleStart -> start
            else -> throw IllegalArgumentException("Not an Apple start: $start")
        }
    }
}
