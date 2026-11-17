package com.rainbowdev.pocket.input

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import com.rainbowdev.pocket.core.FrameScale
import com.rainbowdev.pocket.core.MouseButtons
import kotlin.coroutines.cancellation.CancellationException

/**
 * What a touch surface needs to drive the machine's [mouse]: the picture's
 * touchpad, and touchpads and mouse buttons on the strips. [frameScale] is
 * frame pixels per screen pixel, across and down, of the picture as drawn, so a finger moves
 * the pointer the same distance on the picture and on a strip. [buzz] is a
 * button pressed (follows key haptics).
 */
data class TouchMouse(val mouse: MachineMouse, val frameScale: FrameScale, val buzz: () -> Unit)

/** An [PictureTouchpad] on [touch]'s mouse that moves with [feel], with a hand of its own; let go when it leaves the screen. */
@Composable
fun rememberPictureTouchpad(touch: TouchMouse, feel: TouchpadFeel = TouchpadFeel.DEFAULT): PictureTouchpad {
    val density = LocalDensity.current.density
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val pad = remember(touch.mouse, density, touchSlop) {
        val hand = touch.mouse.hand()
        val handler = Handler(Looper.getMainLooper())
        PictureTouchpad(
            mouse = { dx, dy, down -> hand.move(dx, dy, MouseButtons.primary(down)) },
            sync = hand::sync,
            buzz = touch.buzz,
            timers = TouchpadTimers { delayMs, block ->
                val run = Runnable(block)
                handler.postDelayed(run, delayMs)
                return@TouchpadTimers { handler.removeCallbacks(run) }
            },
            touchSlopPx = touchSlop,
            density = density
        )
    }
    SideEffect {
        pad.frameScale = touch.frameScale
        pad.feel = feel
    }
    DisposableEffect(pad) { onDispose { pad.cancel() } }
    return pad
}

/**
 * Feeds [pad] the finger that went down as [first] until it lifts. If the
 * finger is taken away (another gesture, the surface went, or Android
 * cancelled the touch, as a back swipe from the edge does), the pad lets go.
 * Compose delivers a cancelled touch as an up that is already consumed.
 */
suspend fun AwaitPointerEventScope.followTouchpad(pad: PictureTouchpad, first: PointerInputChange) {
    pad.down(first.position.x, first.position.y, first.uptimeMillis)
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == first.id }
            if (change == null) {
                pad.cancel()
                return
            }
            if (!change.pressed) {
                if (change.isConsumed) {
                    pad.cancel()
                } else {
                    change.consume()
                    pad.up(change.uptimeMillis)
                }
                return
            }
            if (change.positionChanged()) {
                change.consume()
                pad.move(change.position.x, change.position.y, change.uptimeMillis)
            }
        }
    } catch (e: CancellationException) {
        pad.cancel()
        throw e
    }
}
