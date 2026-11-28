package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/**
 * The places on a screen a controller's focus can be sent to by key: a row
 * by its name, a tile by its index, a program's ✕ (with [FocusLandings], to
 * land there after a change; [FocusMemory] to go back there). Each takes
 * [modifier] with its key, before its own clickable.
 */
@Stable
class FocusTargets<K : Any> {
    private val requesters = mutableMapOf<K, FocusRequester>()

    private fun of(key: K) = requesters.getOrPut(key) { FocusRequester() }

    /** The target [key]; before its clickable. */
    fun modifier(key: K): Modifier = Modifier.focusRequester(of(key))

    /** [key] takes the focus; false if it isn't on the screen. */
    fun focus(key: K): Boolean = requesters[key]?.requestFocus() == true

    /** The first of [keys] on the screen takes the focus; false if none is. */
    fun focus(keys: List<K>): Boolean = keys.any(::focus)
}
