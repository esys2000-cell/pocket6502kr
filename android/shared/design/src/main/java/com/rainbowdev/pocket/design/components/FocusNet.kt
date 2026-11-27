package com.rainbowdev.pocket.design.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The safety net under a screen over the game ([SlideOverlay]): if the item
 * a controller's focus was on goes away and nothing gives the focus again,
 * the screen does, so the d-pad is never left on nothing (no frame, dead).
 *
 * The screen's own landings come first: whatever takes the focused item away
 * (a folder opened, a row moved to the other pane, a page closed) says it's
 * about to give the focus somewhere ([landing], [land]), and the net waits
 * for every such landing to finish, however long it takes (a folder read
 * over the network). No count of frames: it steps in only when no landing is
 * under way and the focus is still on nothing.
 */
@Stable
class FocusNet internal constructor() {
    /** Landings under way: the net waits while there are any. */
    internal var underWay by mutableIntStateOf(0)
        private set

    /** A landing announced: [done] once it has given the focus (or found it can't). */
    inner class Landing internal constructor() {
        private var open = true

        fun done() {
            if (open) {
                open = false
                underWay--
            }
        }
    }

    /** Announces a landing; call it before the focused item goes, and [Landing.done] after. */
    fun expect(): Landing {
        underWay++
        return Landing()
    }
}

/** The net of the screen over the game this is on; null elsewhere (a landing then needs no announcing). */
val LocalFocusNet = compositionLocalOf<FocusNet?> { null }

/**
 * Runs [land], a landing (say where the focus goes after a change), with the
 * screen's net waiting for it. For a landing that starts in an effect, the
 * effect itself being how the change is noticed.
 */
suspend fun FocusNet?.landing(land: suspend () -> Unit) {
    val landing = this?.expect()
    try {
        land()
    } finally {
        landing?.done()
    }
}

/**
 * Announces a landing now, before the change that takes the focused item
 * away (a tap's handler), and runs [land] in [scope], the net waiting for it.
 */
fun FocusNet?.land(scope: CoroutineScope, land: suspend () -> Unit) {
    val landing = this?.expect()
    scope.launch {
        try {
            land()
        } finally {
            landing?.done()
        }
    }
}
