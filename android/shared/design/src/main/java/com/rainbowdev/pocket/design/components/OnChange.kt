package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/**
 * Runs [onChange] each time [value] changes, with what it was and what it
 * is, never as it's first seen: a screen's "the content swapped" (a folder
 * listed in place of another, a page closed, FIND's box gone), for its
 * landings ([FocusLandings]).
 */
@Composable
fun <T> OnChange(value: T, onChange: suspend (from: T, to: T) -> Unit) {
    val last = remember { Last(value) }
    LaunchedEffect(value) {
        val from = last.value
        last.value = value
        if (from != value) onChange(from, value)
    }
}

/** What the value was, as last seen: not state, so seeing it changes nothing on the screen. */
private class Last<T>(var value: T)
