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
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.LayoutAwareModifierNode

/**
 * Buttons side by side in one row, for a controller's d-pad, as RetroArch
 * moves (a drive's name, 🔒 and ⏏; a top bar's FIND, ☰ LIST, ✕): ▲ ▼ into
 * the row always land on its first item, whichever button sits nearest, so
 * every row behaves the same whatever buttons it has; ◀ ▶ step through its
 * items in order, and off either end the key goes on (the screen may switch
 * pane) but the focus stays in the row. A [FocusMemory] may still put the
 * focus back on any item. The container takes [focusRow]; each item
 * [rowItem].
 *
 * The order is where the items sit on the screen (left to right; a row that
 * wraps, line by line), so nothing is numbered: a button that shows only
 * sometimes (FIND's box and CLEAR, MOVE TO TITLE) just takes its place.
 */
@Stable
class FocusRow {
    private val items = mutableListOf<RowItemNode>()
    private var at: RowItemNode? = null

    internal fun add(item: RowItemNode) {
        items += item
    }

    internal fun remove(item: RowItemNode) {
        items -= item
        if (at === item) at = null
    }

    internal fun focused(item: RowItemNode) {
        at = item
    }

    /** The row's first item takes the focus (a page opening on its first action); false if it has none on screen. */
    fun focusFirst(): Boolean = inOrder().any { it.requestFocus() }

    /**
     * ◀ ▶: the next item that way that can take the focus takes it (a greyed
     * ▲ on a list's first row is passed over); false off the row's end.
     */
    internal fun step(right: Boolean): Boolean {
        val order = inOrder()
        val from = order.indexOf(at)
        if (from < 0) return false
        val beyond = if (right) order.drop(from + 1) else order.take(from).reversed()
        return beyond.any { it.requestFocus() }
    }

    /** The items placed on screen as they read ([readingOrder]). */
    private fun inOrder(): List<RowItemNode> {
        val placed = items.mapNotNull { item -> item.bounds()?.let { item to it } }
        return readingOrder(placed.map { it.second }).map { placed[it].first }
    }
}

/**
 * The order [boxes] read in, as indices: line by line, top to bottom, each
 * left to right. A line is the boxes that overlap it in height, so buttons
 * of different heights centred on one line stay one line; a box wholly
 * below a line (a row wrapping) starts the next.
 */
internal fun readingOrder(boxes: List<Rect>): List<Int> {
    val lines = mutableListOf<MutableList<Int>>()
    var lineBottom = Float.NEGATIVE_INFINITY
    for (i in boxes.indices.sortedBy { boxes[it].top }) {
        val box = boxes[i]
        if (box.top >= lineBottom) {
            lines += mutableListOf<Int>()
            lineBottom = box.bottom
        } else {
            lineBottom = maxOf(lineBottom, box.bottom)
        }
        lines.last() += i
    }
    return lines.flatMap { line -> line.sortedBy { boxes[it].left } }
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
                    row.focusFirst()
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

/** An item of [row]; before the item's clickable. */
fun Modifier.rowItem(row: FocusRow): Modifier = this then RowItemElement(row)

private data class RowItemElement(val row: FocusRow) : ModifierNodeElement<RowItemNode>() {
    override fun create() = RowItemNode(row)
    override fun update(node: RowItemNode) = node.moveTo(row)
}

/**
 * One item of a [FocusRow]: in the row while it's on screen, where it's
 * placed, the focus it can be given, and the row told when it has it.
 */
internal class RowItemNode(private var row: FocusRow) :
    Modifier.Node(), FocusRequesterModifierNode, FocusEventModifierNode, LayoutAwareModifierNode {
    private var placed: LayoutCoordinates? = null

    /** Where it is on the screen now, or null when it isn't placed. */
    fun bounds(): Rect? = placed?.takeIf { it.isAttached }?.boundsInRoot()

    override fun onAttach() = row.add(this)
    override fun onDetach() {
        row.remove(this)
        placed = null
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        placed = coordinates
    }

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused) row.focused(this)
    }

    fun moveTo(row: FocusRow) {
        if (row === this.row) return
        if (isAttached) this.row.remove(this)
        this.row = row
        if (isAttached) row.add(this)
    }
}

/**
 * One pane of a screen made of panes side by side (the library's drives,
 * cards or list, online pane), for a controller's d-pad: ▲ ▼ stay in it,
 * stopping at its first and last item, never wandering into the pane
 * beside; or, with [below], ▼ past the last item gives the focus to the
 * button under the pane in a bar under the panes ([below] true when one
 * took it). [entry] gives it the focus (its first item); where it was last
 * is the pane's [FocusMemory].
 */
fun Modifier.focusPane(entry: FocusRequester, below: (() -> Boolean)? = null): Modifier =
    focusRequester(entry)
        .focusProperties {
            onExit = {
                when (requestedFocusDirection) {
                    FocusDirection.Up -> cancelFocusChange()
                    // A bar of buttons under the panes: ▼ past the last item goes to the button under this pane.
                    FocusDirection.Down -> if (below == null || !below()) cancelFocusChange()
                }
            }
        }
        .focusGroup()
