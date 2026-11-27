package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/**
 * A screen made of panes side by side, for a controller's d-pad, as
 * RetroArch moves (CONTROLLER_NAVIGATION_GUIDE.md): ▲ ▼ stay in a pane
 * ([focusPane]); ◀ ▶ that nothing in a pane took go to the pane beside,
 * back where the focus was last in it ([FocusMemory]), else its first item.
 * The library (drives, cards or list, online) and PROGRAMS (the disk's
 * files, the card's programs) are built on it.
 *
 * Each pane's container takes [modifier]; its content goes in [Pane], so
 * its items' [remembersFocus] note themselves in its memory; the panes'
 * parent takes [switchesPanes].
 */
@Stable
class FocusPanes<P : Any>(panes: List<P>) {
    private val entries = panes.associateWith { FocusRequester() }
    private val memories = panes.associateWith { FocusMemory() }

    /** The pane a controller's focus is in, or was in last. */
    var now: P by mutableStateOf(panes.first())
        private set

    /** [pane] takes the focus: where it was last there, else its first item. */
    fun enter(pane: P) {
        if (!memories.getValue(pane).restore()) entries.getValue(pane).requestFocus()
    }

    /** ◀ ▶: the pane beside the one the focus is in, among [shown] in their order; false off the end. */
    fun step(right: Boolean, shown: List<P>): Boolean {
        val to = shown.getOrNull(shown.indexOf(now) + if (right) 1 else -1) ?: return false
        enter(to)
        return true
    }

    /** The container of [pane]: ▲ ▼ stay in it (or, with [below], ▼ past its end goes to the button under it: [focusPane]). */
    fun modifier(pane: P, below: (() -> Boolean)? = null): Modifier =
        Modifier
            .onFocusChanged { if (it.hasFocus) now = pane }
            .focusPane(entries.getValue(pane), below)

    /** [content] is [pane]'s: its items' [remembersFocus] note themselves in the pane's memory. */
    @Composable
    fun Pane(pane: P, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalFocusMemory provides memories.getValue(pane), content = content)
    }
}

/** Panes [panes] (in order: [FocusPanes]), remembered across recompositions. */
@Composable
fun <P : Any> rememberFocusPanes(panes: List<P>): FocusPanes<P> = remember { FocusPanes(panes) }

/**
 * The panes' parent: a ◀ ▶ nothing in a pane took (a row's buttons, a grid's
 * cards) goes to the pane beside among [shown] (those on the screen now),
 * never a diagonal search; at the last pane it's taken and nothing moves.
 */
fun <P : Any> Modifier.switchesPanes(panes: FocusPanes<P>, shown: () -> List<P>): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionLeft -> panes.step(right = false, shown())
            Key.DirectionRight -> panes.step(right = true, shown())
            else -> return@onKeyEvent false
        }
        true
    }
