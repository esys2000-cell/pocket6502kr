package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.ModifierNodeElement

/**
 * Buttons side by side in one row, for a controller's d-pad, as RetroArch
 * moves (a drive's name, 🔒 and ⏏; a top bar's FIND, ☰ LIST, ✕; a disk's
 * ☆ BOOT, D1, D2, MOVE TO TITLE): ▲ ▼ into the row always land on its first
 * item, whichever button sits nearest, so every row behaves the same
 * whatever buttons it has; ◀ ▶ step through its items in order, and off
 * either end the key goes on (the screen may switch pane) but the focus
 * stays in the row. A [FocusMemory] may still put the focus back on any
 * item. The container takes [focusRow]; each item [rowItem], numbered from
 * 0 at the left among those shown.
 */
@Stable
class FocusRow {
    private val requesters = mutableMapOf<Int, FocusRequester>()
    internal fun requester(index: Int) = requesters.getOrPut(index) { FocusRequester() }

    /**
     * How many items each index has on screen now. Counted, not a set: as a
     * button goes, the one after takes its index, and which of the two is
     * told first isn't fixed.
     */
    private val shown = mutableMapOf<Int, Int>()
    internal fun show(index: Int) { shown[index] = (shown[index] ?: 0) + 1 }
    internal fun hide(index: Int) {
        val left = (shown[index] ?: 0) - 1
        if (left > 0) shown[index] = left else shown.remove(index)
    }

    /** The item the focus is on, while the row has it. */
    internal var at = 0

    /** ◀ ▶: the item beside the one with the focus takes it; false off the row's end. */
    internal fun step(right: Boolean): Boolean {
        val next = if (right) at + 1 else at - 1
        return next in shown && requester(next).requestFocus()
    }
}

/** The container of [row]'s items: ▲ ▼ enter at the first; steps ◀ ▶ through them; off the row's end the key goes on. */
fun Modifier.focusRow(row: FocusRow): Modifier =
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (event.key) {
            Key.DirectionRight -> row.step(right = true)
            Key.DirectionLeft -> row.step(right = false)
            else -> false
        }
    }
        .focusProperties {
            onEnter = {
                if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                    row.requester(0).requestFocus()
                }
            }
            // Off the row's end the focus doesn't wander to whatever lies that way; a screen that
            // switches panes there does it itself, with the key.
            onExit = {
                if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) {
                    cancelFocusChange()
                }
            }
        }
        .focusGroup()

/** Item [index] of [row] (0 at the left among those shown); before the item's clickable. */
fun Modifier.rowItem(row: FocusRow, index: Int): Modifier =
    this then RowItemElement(row, index)
        .focusRequester(row.requester(index))
        .onFocusChanged { if (it.isFocused) row.at = index }

/** Tells [row] item [index] is on screen while it's attached, so ◀ ▶ never aim at a button that's gone. */
private data class RowItemElement(val row: FocusRow, val index: Int) : ModifierNodeElement<RowItemNode>() {
    override fun create() = RowItemNode(row, index)
    override fun update(node: RowItemNode) = node.moveTo(row, index)
}

private class RowItemNode(private var row: FocusRow, private var index: Int) : Modifier.Node() {
    override fun onAttach() = row.show(index)
    override fun onDetach() = row.hide(index)

    fun moveTo(row: FocusRow, index: Int) {
        if (isAttached) this.row.hide(this.index)
        this.row = row
        this.index = index
        if (isAttached) row.show(index)
    }
}

/**
 * One pane of a screen made of panes side by side (the library's drives,
 * cards or list, online pane), for a controller's d-pad: ▲ ▼ stay in it,
 * stopping at its first and last item, never wandering into the pane
 * beside. [entry] gives it the focus (its first item); where it was last
 * is the pane's [FocusMemory].
 */
fun Modifier.focusPane(entry: FocusRequester): Modifier =
    focusRequester(entry)
        .focusProperties {
            onExit = {
                if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                    cancelFocusChange()
                }
            }
        }
        .focusGroup()
