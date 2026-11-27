package com.rainbowdev.pocket.design.hints

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The screen's hint host (HINTS_DESIGN.md). Wraps the whole screen: gives
 * [content] the [HintTargets] its [hintTarget] tags report to, ticks [hints],
 * and draws the hint showing over everything, without taking any touches.
 * A touch anywhere closes the hint and still does what it does. Popups have
 * their own window, so each wraps its content in a [PopupHintHost].
 */
@Composable
fun HintHost(hints: HintController, content: @Composable () -> Unit) {
    LaunchedEffect(hints) {
        while (true) {
            hints.tick(SystemClock.uptimeMillis())
            delay(TICK_MS)
        }
    }
    CompositionLocalProvider(LocalHintController provides hints) {
        HostBox(hints, dialog = false, modifier = Modifier.fillMaxSize(), content = content)
    }
}

/**
 * A popup's hint host: its targets count while it's open, DIALOG is the
 * layer in front meanwhile (so nothing points behind it), and a hint at one
 * of its targets is drawn inside it. Outside a [HintHost], just [content].
 */
@Composable
fun PopupHintHost(content: @Composable () -> Unit) {
    val hints = LocalHintController.current
    if (hints == null) content() else HostBox(hints, dialog = true, modifier = Modifier, content = content)
}

/**
 * A screen that slides over another in the same window (PROGRAMS
 * over a title page, a control's settings over the editor): the screen
 * under it is still there, its targets still tagged, so without this a
 * hint would point through it at a button you can't see. Works like a
 * popup's host: nothing behind shows a hint while it's open.
 */
@Composable
fun HintCover(content: @Composable () -> Unit) = PopupHintHost(content)

/** Provided by [HintHost], so popups (their own windows) find the controller. */
private val LocalHintController = staticCompositionLocalOf<HintController?> { null }

@Composable
private fun HostBox(hints: HintController, dialog: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val targets = remember { HintTargets() }
    DisposableEffect(hints, targets) {
        hints.attach(targets, dialog)
        onDispose { hints.detach(targets) }
    }
    // Targets are in window pixels; this box may not be at the window's corner.
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Where the hint's bubble is in this box, as last placed.
    val bubble = remember { mutableStateOf<HintRect?>(null) }
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow() }
            // A controller's press closes the hint as a touch does, and goes on to what it was for.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) hints.keyPressed(SystemClock.uptimeMillis())
                false
            }
            .pointerInput(hints) {
                // Sees every touch first: any closes the hint (one that stays on a scroll
                // waits to hear whether the touch moved). One on the bubble is the bubble's
                // alone, so nothing it covers is pressed; any other goes on as it was.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val onBubble = bubble.value?.contains(down.position.x, down.position.y) == true
                    hints.touchDown(SystemClock.uptimeMillis())
                    if (onBubble) down.consume()
                    var moved = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (onBubble) event.changes.forEach { it.consume() }
                        if (event.changes.any { (it.position - down.position).getDistance() > viewConfiguration.touchSlop }) moved = true
                    } while (event.changes.any { it.pressed })
                    hints.touchEnded(SystemClock.uptimeMillis(), moved)
                }
            }
    ) {
        CompositionLocalProvider(LocalHintTargets provides targets) { content() }
        val spec = hints.current
        val rects = spec?.targets?.map { targets[it]?.shifted(-origin.x, -origin.y) }
        if (spec != null && rects != null && rects.all { it != null }) {
            Box(Modifier.matchParentSize()) { HintOverlay(spec, rects.filterNotNull()) { bubble.value = it } }
        }
    }
}

/**
 * The frames and gesture at the targets, the bubble, and an arrow to each
 * target. [onBubble] hears where the bubble is placed, and null once it's gone.
 */
@Composable
private fun HintOverlay(spec: HintSpec, rects: List<HintRect>, onBubble: (HintRect?) -> Unit) {
    var placement by remember(spec) { mutableStateOf<HintPlacement?>(null) }
    DisposableEffect(Unit) { onDispose { onBubble(null) } }
    rects.forEachIndexed { i, rect ->
        // The gesture plays on the main target; the others get the frame only.
        HintGestureLayer(spec, rect, showGesture = i == 0)
    }
    Layout(
        content = { HintBubble(spec) },
        modifier = Modifier.fillMaxSize(),
        measurePolicy = OverlayPolicy { measurables, constraints ->
            val screenW = constraints.maxWidth.toFloat()
            val screenH = constraints.maxHeight.toFloat()
            // Beside one target, the bubble narrows (to BUBBLE_MIN_WIDTH) rather than land over it.
            val widest = if (rects.size >= 2) BUBBLE_MAX_WIDTH.toPx() else HintPlacements.widthBeside(
                rects[0], BUBBLE_MAX_WIDTH.toPx(), BUBBLE_MIN_WIDTH.toPx(), screenW, screenH, ARROW_LENGTH.toPx(), SCREEN_MARGIN.toPx()
            )
            val bubble = measurables.single().measure(
                constraints.copy(minWidth = 0, minHeight = 0, maxWidth = minOf(widest.toInt(), constraints.maxWidth))
            )
            val w = bubble.width.toFloat()
            val h = bubble.height.toFloat()
            val at = if (rects.size >= 2) {
                HintPlacements.placeBetween(rects[0], rects[1], w, h, screenW, screenH, SCREEN_MARGIN.toPx())
            } else {
                HintPlacements.place(
                    rects[0], w, h, screenW, screenH, ARROW_LENGTH.toPx(), SCREEN_MARGIN.toPx(),
                    keepClear = handZone(spec.gesture, rects[0], density)
                )
            }
            if (placement != at) placement = at
            onBubble(HintRect(at.x, at.y, at.x + w, at.y + h))
            layout(constraints.maxWidth, constraints.maxHeight) {
                bubble.place(at.x.toInt(), at.y.toInt())
            }
        }
    )
    val at = placement ?: return
    val accent = spec.accent()
    Canvas(Modifier.fillMaxSize()) {
        val half = 7.dp.toPx()
        val head = ARROW_LENGTH.toPx()
        at.arrows.forEach { arrow ->
            val horizontal = arrow.side == HintSide.LEFT || arrow.side == HintSide.RIGHT
            val length = if (horizontal) kotlin.math.abs(arrow.tipX - arrow.baseX) else kotlin.math.abs(arrow.tipY - arrow.baseY)
            // A line from the bubble to where the arrowhead starts, then the head.
            val dir = if (horizontal) Offset(sign(arrow.tipX - arrow.baseX), 0f) else Offset(0f, sign(arrow.tipY - arrow.baseY))
            val tip = Offset(arrow.tipX, arrow.tipY)
            val headBase = tip - dir * head.coerceAtMost(length)
            if (length > head) {
                drawLine(accent, Offset(arrow.baseX, arrow.baseY), headBase, strokeWidth = 2.dp.toPx())
            }
            val across = if (horizontal) Offset(0f, half) else Offset(half, 0f)
            val path = Path().apply {
                moveTo(headBase.x - across.x, headBase.y - across.y)
                lineTo(headBase.x + across.x, headBase.y + across.y)
                lineTo(tip.x, tip.y)
                close()
            }
            drawPath(path, accent)
        }
    }
}

private fun sign(v: Float) = if (v < 0f) -1f else 1f

private const val TICK_MS = 200L
private val ARROW_LENGTH = 12.dp
private val SCREEN_MARGIN = 8.dp

/**
 * A layer that fills its host and takes no room of its own: asked how big
 * it would like to be (a drop-down menu asks its content before sizing
 * itself), it says nothing, so only the host's own content sizes the host.
 */
private class OverlayPolicy(private val place: MeasureScope.(List<Measurable>, Constraints) -> MeasureResult) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult =
        place(measurables, constraints)

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = 0
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = 0
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = 0
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = 0
}

