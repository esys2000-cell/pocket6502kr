package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Where a controller's focus was last in one pane of a screen (the
 * library's drives, its cards), so ◀ ▶ back into the pane go straight
 * there. Items take [remembersFocus] under a key of their own; the pane
 * provides its memory as [LocalFocusMemory]. (Compose's focusRestorer
 * remembers only a group's direct child: through the layers of a pane, a
 * scroller, a grid, it came back to the pane's first item.)
 */
@Stable
class FocusMemory {
    private val requesters = mutableMapOf<Any, FocusRequester>()
    private var last: Any? = null

    internal fun requester(key: Any) = requesters.getOrPut(key) { FocusRequester() }

    internal fun focused(key: Any) {
        last = key
    }

    /** Puts the focus back on the item that had it last in this pane; false if there's none to go back to. */
    fun restore(): Boolean {
        val key = last ?: return false
        return requesters[key]?.requestFocus() == true
    }
}

/** The pane's memory its items note themselves in; none outside a pane that has one. */
val LocalFocusMemory = compositionLocalOf<FocusMemory?> { null }

/** This item, under [key] (unique in its pane), is one the pane goes back to; before the item's clickable. */
fun Modifier.remembersFocus(key: Any): Modifier = composed {
    val memory = LocalFocusMemory.current ?: return@composed Modifier
    focusRequester(memory.requester(key)).onFocusChanged { if (it.isFocused) memory.focused(key) }
}

/**
 * A bar of buttons under a list (SAVE STATES' RESUME…, PROFILES' USE…): ▲
 * from it goes back to where the focus was last in the list ([memory]),
 * else to the list's [entry], not to whichever item sits nearest above.
 */
fun Modifier.upReturnsTo(memory: FocusMemory, entry: FocusRequester): Modifier =
    onKeyEvent { event ->
        event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp &&
            (memory.restore() || entry.requestFocus())
    }
