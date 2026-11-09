package com.rainbowdev.pocket.ui

import android.view.MotionEvent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.input.CapturedMouse
import com.rainbowdev.pocket.input.PictureTouchpad
import com.rainbowdev.pocket.input.TouchMouse
import com.rainbowdev.pocket.input.followTouchpad
import com.rainbowdev.pocket.input.rememberPictureTouchpad

/**
 * The picture as a touchpad for the machine's mouse ([PictureTouchpad]). One
 * finger, moving the pointer at [touch]'s scale. A real mouse clicked on it
 * is captured for the machine ([mouse]).
 */
@Composable
fun PictureTouchpadLayer(touch: TouchMouse, mouse: CapturedMouse, modifier: Modifier = Modifier) {
    val pad = rememberPictureTouchpad(touch)
    // A captured mouse: its events go to the machine through a view of its
    // own (CapturedMouseView: Android sends them to the focused view only),
    // and the capture ends when CapturedMouse says so or the picture goes.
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
        mouse.requests.collect { if (!captureView.capture()) mouse.captureFailed() }
    }
    LaunchedEffect(captureView, mouse) {
        mouse.releases.collect { captureView.releasePointerCapture() }
    }
    Box(
        modifier
            .hintTarget(HintTarget.PICTURE_TOUCHPAD)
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
                        mouse.click(currentEvent.buttons.toButtonState())
                        return@awaitEachGesture
                    }
                    followTouchpad(pad, first)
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
