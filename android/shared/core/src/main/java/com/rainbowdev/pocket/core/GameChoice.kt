package com.rainbowdev.pocket.core

/**
 * What a game's page chose for how BOOT starts it (its MODEL, its ROM):
 * nothing ([Default]), so BOOT goes by the app's rule (SYS → MODEL's model,
 * AUTO's ROM); or the game's [Own], which BOOT always starts it on.
 */
sealed interface GameChoice<out T> {
    /** Nothing chosen: SYS on the MODEL drum, AUTO on the ROM drum. */
    data object Default : GameChoice<Nothing>

    /** Chosen on the game's page. */
    data class Own<out T>(val value: T) : GameChoice<T>

    companion object {
        /** As a game's edits keep it, where no entry is no choice: [Own] when there's [value], else [Default]. */
        fun <T : Any> of(value: T?): GameChoice<T> = value?.let(::Own) ?: Default
    }
}
