package com.rainbowdev.pocket.design.components

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key

/**
 * The controller's rules for moving through the app, as RetroArch moves
 * (CONTROLLER_NAVIGATION_GUIDE.md section 2), apart from the Compose that
 * carries them out ([focusRow], [focusPane], [FocusPanes], [TypingBox]), so
 * each is a sentence with a JVM test (NavigationRulesTest).
 */

/** A d-pad press, as the rules see it. */
enum class Dpad {
    UP, DOWN, LEFT, RIGHT;

    val vertical: Boolean get() = this == UP || this == DOWN

    companion object {
        /** The d-pad press [event] is, as it goes down; null for any other key, or a key's release. */
        fun of(event: KeyEvent): Dpad? {
            if (event.type != KeyEventType.KeyDown) return null
            return when (event.key) {
                Key.DirectionUp -> UP
                Key.DirectionDown -> DOWN
                Key.DirectionLeft -> LEFT
                Key.DirectionRight -> RIGHT
                else -> null
            }
        }

        /** The press a focus move was asked with; null for one that isn't a d-pad's (a request from code). */
        fun of(direction: FocusDirection): Dpad? = when (direction) {
            FocusDirection.Up -> UP
            FocusDirection.Down -> DOWN
            FocusDirection.Left -> LEFT
            FocusDirection.Right -> RIGHT
            else -> null
        }
    }
}

/** Buttons side by side in a list ([FocusRow]). */
object RowRules {
    /** ▲ ▼ into a row land on its first item, whatever was used in it before; one rule for every row. */
    fun entersOnFirst(press: Dpad?): Boolean = press?.vertical == true

    /** Off a row's end the focus stays in it with ◀ ▶ (a screen switches panes from the key itself); ▲ ▼ leave it. */
    fun staysOnLeaving(press: Dpad?): Boolean = press == Dpad.LEFT || press == Dpad.RIGHT

    /**
     * ◀ ▶ from [at] in [order] (the row's items as they read): the items to
     * try, nearest first, so one that can't take the focus (a greyed button)
     * is passed over; nothing past the row's end, and nothing from an item
     * that isn't in it.
     */
    fun <T> beyond(order: List<T>, at: T?, right: Boolean): List<T> {
        val from = order.indexOf(at)
        if (from < 0) return emptyList()
        return if (right) order.drop(from + 1) else order.take(from).reversed()
    }
}

/** One pane of a screen made of panes ([focusPane], [FocusPanes]). */
object PaneRules {
    /** What a press nothing in the pane took does at its edge. */
    enum class Edge { STAY, TO_BAR_BELOW, LEAVE }

    /**
     * ▲ stops at a pane's top; ▼ at its bottom, unless a bar of buttons sits
     * under the panes ([hasBarBelow]), which it goes to; ◀ ▶ are the screen's
     * (the pane beside), never a diagonal search.
     */
    fun atEdge(press: Dpad?, hasBarBelow: Boolean): Edge = when (press) {
        Dpad.UP -> Edge.STAY
        Dpad.DOWN -> if (hasBarBelow) Edge.TO_BAR_BELOW else Edge.STAY
        Dpad.LEFT, Dpad.RIGHT, null -> Edge.LEAVE
    }

    /** ◀ ▶ between panes: the pane beside [now] among [shown] (those on the screen, in order); null past the end. */
    fun <P> beside(shown: List<P>, now: P, right: Boolean): P? =
        shown.getOrNull(shown.indexOf(now) + if (right) 1 else -1)?.takeIf { now in shown }
}

/** A text box a controller passes over like a button ([TypingBox]). */
object TypingRules {
    /** A press on a text box, as typing sees it. */
    enum class Press { CONFIRM, UP, DOWN, OTHER }

    /** What a press does. */
    enum class Then { START_TYPING, STOP_AND_MOVE, NOTHING }

    /** A (or ENTER) on the box starts typing; ▲ ▼ while typing stop it and move on; anything else is the box's own. */
    fun on(press: Press, typing: Boolean): Then = when {
        press == Press.CONFIRM && !typing -> Then.START_TYPING
        (press == Press.UP || press == Press.DOWN) && typing -> Then.STOP_AND_MOVE
        else -> Then.NOTHING
    }
}
