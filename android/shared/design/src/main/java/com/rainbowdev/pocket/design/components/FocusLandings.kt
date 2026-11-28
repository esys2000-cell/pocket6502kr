package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos

/**
 * Where a controller's focus goes after a change takes away the item it was
 * on (a folder opened, a row moved to the other pane, a page closed): its
 * landings (CONTROLLER_NAVIGATION_GUIDE.md). Whatever makes the change asks
 * for one with [land], from a tap's handler or from the change seen
 * ([OnChange]); a screen's [RunFocusLandings] runs them once that change is
 * on the screen. One place decides when, rather than each screen waiting
 * its own way.
 *
 * A screen over the game runs its own, with a safety net under them: if the
 * focus is still on nothing once no landing is left to run, the screen gives
 * it again ([SlideOverlay]). Asking is the announcing: a landing can't be
 * forgotten by the net.
 */
@Stable
class FocusLandings internal constructor() {
    private val queued = mutableStateListOf<suspend () -> Unit>()

    /** Goes up with each landing asked for: what [RunFocusLandings] wakes on. */
    internal var asked by mutableIntStateOf(0)
        private set

    /** Landings running now. */
    internal var running by mutableStateOf(false)

    /** Landings asked for and not yet over: the net waits while there are any. */
    internal val underWay: Boolean get() = queued.isNotEmpty() || running

    /**
     * Asks for [land] (giving the focus somewhere), to run once the change it
     * comes with is on the screen: laid out, its rows there to be focused.
     */
    fun land(land: suspend () -> Unit) {
        queued += land
        asked++
    }

    internal fun take(): List<suspend () -> Unit> = queued.toList().also { queued.clear() }
}

/** The landings of the screen this is on: the game screen's, or a screen's over it ([SlideOverlay]). */
val LocalFocusLandings = compositionLocalOf<FocusLandings?> { null }

/** A screen's landings, remembered. */
@Composable
fun rememberFocusLandings(): FocusLandings = remember { FocusLandings() }

/**
 * Runs [landings] as they're asked for, once their change is on the
 * screen. A landing comes with its change (asked in the same tap's handler,
 * or by the composition that applied it), and Compose's frame goes:
 * recompose (at the frame's start, with the frame callbacks), then lay out
 * (later in that frame). So the first frame awaited is the one that
 * recomposes the change (or one after it), and the start of the frame after
 * that is after its layout: the rows are there, a lazy list's included.
 * Not a guess at time: the order of Compose's frame. This is the one place
 * that waits so.
 */
@Composable
fun RunFocusLandings(landings: FocusLandings) {
    // One loop for the screen's life, taking each ask in turn: none cut short by the next, none dropped.
    LaunchedEffect(landings) {
        snapshotFlow { landings.asked }.collect {
            if (!landings.underWay) return@collect
            landings.running = true
            try {
                withFrameNanos { } // the frame that recomposes the change
                withFrameNanos { } // the next one: the change has been laid out
                landings.take().forEach { it() }
            } finally {
                landings.running = false
            }
        }
    }
}
