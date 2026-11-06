package com.pocket6502.ui

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.pocket6502.core.EmulatorViewModel
import com.pocket6502.core.FrameSize
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.input.CapturedMouse
import com.pocket6502.input.IigsTouchpad
import com.pocket6502.input.TouchpadTimers
import kotlin.coroutines.cancellation.CancellationException

/**
 * The IIgs picture as a touchpad for its mouse ([IigsTouchpad]). One finger;
 * the picture is drawn fit-centred in this box, so a finger's move is scaled
 * by the [frame]'s size (with or without its border) over the drawn picture's.
 * A real mouse clicked on it is captured for the IIgs ([CapturedMouse]).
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
    // A captured mouse: its events go to the machine through a view of its
    // own (CapturedMouseView: Android sends them to the focused view only),
    // and the capture ends when CapturedMouse says so or the picture goes.
    val mouse = emulator.capturedMouse
    val context = LocalContext.current
    val captureView = remember(context) { CapturedMouseView(context) }
    DisposableEffect(captureView, mouse) {
        captureView.onCapturedEvent = { event ->
            mouse.motion(event.relativeMove(MotionEvent::getX, MotionEvent::getHistoricalX),
                event.relativeMove(MotionEvent::getY, MotionEvent::getHistoricalY), event.buttonState)
        }
        onDispose {
            captureView.onCapturedEvent = null
            captureView.releasePointerCapture()
            mouse.over(false)
        }
    }
    LaunchedEffect(captureView, mouse) {
        mouse.releases.collect { captureView.releasePointerCapture() }
    }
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
            .hintTarget(HintTarget.IIGS_TOUCHPAD)
            // A real mouse over the picture, for the "use the mouse" hint.
            .pointerInput(mouse) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.none { it.type == PointerType.Mouse }) continue
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> mouse.over(true)
                            PointerEventType.Exit -> mouse.over(false)
                        }
                    }
                }
            }
            .pointerInput(pad) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    if (first.type == PointerType.Mouse) {
                        // A mouse click captures the mouse for the IIgs; the click itself isn't one.
                        if (mouse.click(currentEvent.buttons.toButtonState())) {
                            val captured = captureView.capture()
                            if (!captured) mouse.captureFailed()
                        }
                        return@awaitEachGesture
                    }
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
    ) {
        // A plain View refuses touches and clicks (its onTouchEvent is false),
        // so they still reach the Box's gestures: it only gets the captured mouse.
        AndroidView(factory = { captureView }, modifier = Modifier.matchParentSize())
    }
}

/**
 * A captured mouse event's move on one axis: its [current] value plus every
 * [historical] one batched into it (each is a move since the one before).
 */
private fun MotionEvent.relativeMove(
    current: MotionEvent.() -> Float,
    historical: MotionEvent.(Int) -> Float
): Float = (0 until historySize).sumOf { historical(it).toDouble() }.toFloat() + current()

/** Compose's held buttons as MotionEvent's button bits (what [CapturedMouse] reads). */
private fun PointerButtons.toButtonState(): Int =
    (if (isPrimaryPressed) MotionEvent.BUTTON_PRIMARY else 0) or
        (if (isSecondaryPressed) MotionEvent.BUTTON_SECONDARY else 0) or
        (if (isTertiaryPressed) MotionEvent.BUTTON_TERTIARY else 0)
