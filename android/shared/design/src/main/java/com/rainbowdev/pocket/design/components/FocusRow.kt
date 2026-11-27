package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Buttons side by side in one row, for a controller's d-pad, as RetroArch
 * moves (a drive's name, 🔒 and ⏏; a top bar's FIND, ☰ LIST, ✕): ▲ ▼ land
 * only on the row's first item, never along the row; ◀ ▶ step through its
 * items in order, and off either end the key goes on (the screen switches
 * pane). The container takes [focusRow]; each item [rowItem], numbered from
 * 0 at the left among those shown.
 */
@Stable
class FocusRow {
    private val requesters = mutableMapOf<Int, FocusRequester>()
    internal fun requester(index: Int) = requesters.getOrPut(index) { FocusRequester() }

    /** The item the focus is on, while the row has it. */
    internal var at by mutableIntStateOf(0)

    /** ◀ ▶ are moving the focus along the row: the item asked for may take it. */
    internal var stepping by mutableStateOf(false)

    /** Item [index] can take the focus: the first always, the one that has it, or one ◀ ▶ asked for. */
    internal fun reachable(index: Int) = index == 0 || index == at || stepping

    /** ◀ ▶: the item beside the one with the focus takes it; false off the row's end. */
    internal fun step(right: Boolean): Boolean {
        val next = requesters[if (right) at + 1 else at - 1] ?: return false
        stepping = true
        try {
            return next.requestFocus()
        } finally {
            stepping = false
        }
    }
}

/** The container of [row]'s items: steps ◀ ▶ through them; off the row's end the key goes on. */
fun Modifier.focusRow(row: FocusRow): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionRight -> row.step(right = true)
            Key.DirectionLeft -> row.step(right = false)
            else -> false
        }
    }

/** Item [index] of [row] (0 at the left among those shown); before the item's clickable. */
fun Modifier.rowItem(row: FocusRow, index: Int): Modifier =
    focusRequester(row.requester(index))
        .onFocusChanged { if (it.isFocused) row.at = index }
        .focusProperties { canFocus = row.reachable(index) }

/**
 * One pane of a screen made of panes side by side (the library's drives,
 * cards or list, online pane), for a controller's d-pad: ▲ ▼ stay in it,
 * stopping at its first and last item, never wandering into the pane
 * beside; [entry] gives it the focus back where it was last (◀ ▶ from the
 * pane beside: the screen decides which pane that is).
 *
 * Two groups, one in the other: focusRestorer sets its own "on exit" (it
 * saves the focused item there), which would replace this pane's if they
 * were one, and ▲ ▼ would leave the pane after all.
 */
fun Modifier.focusPane(entry: FocusRequester): Modifier =
    focusRequester(entry)
        .focusRestorer()
        .focusProperties {
            onExit = {
                if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                    cancelFocusChange()
                }
            }
        }
        .focusGroup()
