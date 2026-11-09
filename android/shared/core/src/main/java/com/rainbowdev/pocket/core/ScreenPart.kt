package com.rainbowdev.pocket.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * One owner's part of what the screen shows: read now, and changed in one
 * step. The screen's state is one value holding every owner's part (so a
 * frame never shows half a change); each owner is handed only its own
 * part, so it needn't know the others' types.
 */
interface ScreenPart<T> {
    val current: T

    fun update(change: (T) -> T)

    companion object {
        /** A part standing alone, e.g. for an owner's tests. */
        fun <T> of(initial: T): ScreenPart<T> = MutableStateFlow(initial).part({ it }) { _, part -> part }
    }
}

/** The part of this state that [get] reads and [set] puts back. */
fun <S, T> MutableStateFlow<S>.part(get: (S) -> T, set: (S, T) -> S): ScreenPart<T> = object : ScreenPart<T> {
    override val current: T get() = get(value)

    override fun update(change: (T) -> T) = this@part.update { state -> set(state, change(get(state))) }
}
