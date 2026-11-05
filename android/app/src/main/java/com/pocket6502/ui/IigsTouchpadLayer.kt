package com.pocket6502.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.FrameSize
import com.pocket6502.input.IigsTouchpad
import com.pocket6502.input.TouchpadTimers
import kotlin.coroutines.cancellation.CancellationException

/**
 * The IIgs picture as a touchpad for its mouse ([IigsTouchpad]). One finger;
 * the picture is drawn fit-centred in this box, so a finger's move is scaled
 * by the [frame]'s size (with or without its border) over the drawn picture's.
 */
@Composable
fun IigsTouchpadLayer(emulator: EmulatorViewModel, frame: FrameSize, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val pad = remember(emulator, density, touchSlop) {
        val handler = Handler(Looper.getMainLooper())
        IigsTouchpad(
            mouse = emulator::mouseMove,
            sync = emulator::mouseSync,
            buzz = emulator.haptics::keyPressed,        // touch and hold pressed the button; follows key haptics
            timers = TouchpadTimers { delayMs, block ->
                val run = Runnable(block)
                handler.postDelayed(run, delayMs)
                return@TouchpadTimers { handler.removeCallbacks(run) }
            },
            touchSlopPx = touchSlop,
            density = density
        )
    }
    DisposableEffect(pad) { onDispose { pad.cancel() } }
    // The box's size and the frame's: either changes the scale.
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    SideEffect {
        if (boxSize.width > 0 && boxSize.height > 0) {
            pad.frameScale = maxOf(
                frame.width.toFloat() / boxSize.width,
                frame.height.toFloat() / boxSize.height
            )
        }
    }
    Box(
        modifier
            .onSizeChanged { boxSize = it }
            .pointerInput(pad) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    pad.down(first.position.x, first.position.y, first.uptimeMillis)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == first.id }
                            if (change == null) {
                                pad.cancel()
                                break
                            }
                            if (change.changedToUp()) {
                                change.consume()
                                pad.up(change.uptimeMillis)
                                break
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
            }
    )
}
