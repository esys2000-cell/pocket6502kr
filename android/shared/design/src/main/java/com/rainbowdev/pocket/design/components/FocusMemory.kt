package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import android.util.Log
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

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
    focusRequester(memory.requester(key)).onFocusChanged {
        // DIAGNOSTIC (temporary): every remembered item's focus, for the library opening on CHANGE FOLDER.
        Log.d("PocketFocus", "item $key: isFocused=${it.isFocused}")
        if (it.isFocused) memory.focused(key)
    }
}
