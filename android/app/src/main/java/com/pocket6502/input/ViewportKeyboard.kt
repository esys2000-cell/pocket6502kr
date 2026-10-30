package com.pocket6502.input

import android.graphics.Paint
import android.view.ViewConfiguration
import android.widget.OverScroller
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.pocket6502.R
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.hypot
import com.pocket6502.ui.theme.Pocket6502Colors
import androidx.compose.ui.graphics.toArgb
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

enum class KeyboardViewportSide {
    LEFT,
    RIGHT
}

data class KeyboardCameraConfig(
    val scale: Float = 1f,
    val horizontalFraction: Float = 0f,
    val verticalFraction: Float = 0.5f,
    val locked: Boolean = true
)

private data class PlacedCanvasKey(
    val keyDef: KeyDef,
    val rect: Rect
)

private const val MIN_KEYBOARD_SCALE = 0.32f
private const val MAX_KEYBOARD_SCALE = 1.75f

@Composable
fun ViewportKeyboard(
    side: KeyboardViewportSide,
    layout: ViewportKeyboardLayout,
    camera: KeyboardCameraConfig,
    activeActions: Set<String>,
    onCameraChange: (KeyboardCameraConfig) -> Unit,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    cancellationKey: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyTypeface = remember(context) {
        ResourcesCompat.getFont(context, R.font.phosphor_ii)
            ?: android.graphics.Typeface.MONOSPACE
    }
    val minimumFlingVelocity =
        ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    val baseGapPx = with(density) { 3.dp.toPx() }
    var pressedKeyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var liveCamera by remember { mutableStateOf(camera) }
    LaunchedEffect(camera) { liveCamera = camera }
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)

    fun updateAndCommitCamera(next: KeyboardCameraConfig) {
        liveCamera = next
        onCameraChange(next)
    }

    BoxWithConstraints(
        modifier = modifier
            .background(Pocket6502Colors.EditorSurface)
    ) {
        val viewportWidth = constraints.maxWidth.toFloat()
        val viewportHeight = constraints.maxHeight.toFloat()
        val fitKeySize = (
            (viewportHeight - baseGapPx * (layout.heightUnits - 1f)) /
                layout.heightUnits
            )
            .coerceAtLeast(1f)
        val keySize = fitKeySize * liveCamera.scale
        val gap = baseGapPx * liveCamera.scale
        val pitch = keySize + gap

        val contentWidth = layout.widthUnits * pitch - gap
        val contentHeight = layout.heightUnits * pitch - gap
        val horizontalTravel = kotlin.math.abs(contentWidth - viewportWidth)
        val verticalTravel = kotlin.math.abs(contentHeight - viewportHeight)
        val originX = if (contentWidth <= viewportWidth) {
            horizontalTravel * liveCamera.horizontalFraction.coerceIn(0f, 1f)
        } else {
            -horizontalTravel * liveCamera.horizontalFraction.coerceIn(0f, 1f)
        }
        val originY = if (contentHeight <= viewportHeight) {
            verticalTravel * liveCamera.verticalFraction.coerceIn(0f, 1f)
        } else {
            -verticalTravel * liveCamera.verticalFraction.coerceIn(0f, 1f)
        }

        val placedKeys = layout.keys.map { key ->
            val x = originX + key.x * pitch
            val y = originY + key.y * pitch
            val width = key.width * pitch - gap
            val height = key.height * pitch - gap
            PlacedCanvasKey(
                keyDef = key.keyDef,
                rect = Rect(x, y, x + width, y + height)
            )
        }
        val currentCamera by rememberUpdatedState(liveCamera)
        // The touch handler below lives across recompositions (it only
        // restarts on lock/size changes), so it must read the keys' current
        // positions, not the ones from when it started. Otherwise a layout or
        // camera change leaves taps hitting where keys used to be.
        val currentPlacedKeys by rememberUpdatedState(placedKeys)

        fun transformCamera(
            source: KeyboardCameraConfig,
            centroid: Offset,
            pan: Offset,
            gestureZoom: Float
        ): KeyboardCameraConfig {
            val sourceKeySize = fitKeySize * source.scale
            val sourceGap = baseGapPx * source.scale
            val sourcePitch = sourceKeySize + sourceGap
            val sourceContentWidth = layout.widthUnits * sourcePitch - sourceGap
            val sourceContentHeight = layout.heightUnits * sourcePitch - sourceGap
            val sourceTravelX = kotlin.math.abs(sourceContentWidth - viewportWidth)
            val sourceTravelY = kotlin.math.abs(sourceContentHeight - viewportHeight)
            val sourceOriginX = if (sourceContentWidth <= viewportWidth) {
                sourceTravelX * source.horizontalFraction.coerceIn(0f, 1f)
            } else {
                -sourceTravelX * source.horizontalFraction.coerceIn(0f, 1f)
            }
            val sourceOriginY = if (sourceContentHeight <= viewportHeight) {
                sourceTravelY * source.verticalFraction.coerceIn(0f, 1f)
            } else {
                -sourceTravelY * source.verticalFraction.coerceIn(0f, 1f)
            }

            val nextScale =
                (source.scale * gestureZoom).coerceIn(MIN_KEYBOARD_SCALE, MAX_KEYBOARD_SCALE)
            val nextKeySize = fitKeySize * nextScale
            val nextGap = baseGapPx * nextScale
            val nextPitch = nextKeySize + nextGap
            val nextContentWidth = layout.widthUnits * nextPitch - nextGap
            val nextContentHeight = layout.heightUnits * nextPitch - nextGap
            val nextTravelX = kotlin.math.abs(nextContentWidth - viewportWidth)
            val nextTravelY = kotlin.math.abs(nextContentHeight - viewportHeight)

            val relativeX = if (sourceContentWidth > 0f) {
                ((centroid.x - sourceOriginX) / sourceContentWidth).coerceIn(0f, 1f)
            } else {
                0f
            }
            val relativeY = if (sourceContentHeight > 0f) {
                ((centroid.y - sourceOriginY) / sourceContentHeight).coerceIn(0f, 1f)
            } else {
                0f
            }
            val desiredOriginX = centroid.x - relativeX * nextContentWidth + pan.x
            val desiredOriginY = centroid.y - relativeY * nextContentHeight + pan.y
            val nextHorizontalFraction = if (nextTravelX > 0f) {
                if (nextContentWidth <= viewportWidth) {
                    desiredOriginX.coerceIn(0f, nextTravelX) / nextTravelX
                } else {
                    (-desiredOriginX).coerceIn(0f, nextTravelX) / nextTravelX
                }
            } else {
                source.horizontalFraction
            }
            val nextVerticalFraction = if (nextTravelY > 0f) {
                if (nextContentHeight <= viewportHeight) {
                    desiredOriginY.coerceIn(0f, nextTravelY) / nextTravelY
                } else {
                    (-desiredOriginY).coerceIn(0f, nextTravelY) / nextTravelY
                }
            } else {
                source.verticalFraction
            }

            return source.copy(
                scale = nextScale,
                horizontalFraction = nextHorizontalFraction,
                verticalFraction = nextVerticalFraction
            )
        }

        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(
                    liveCamera.locked,
                    viewportWidth,
                    viewportHeight,
                    cancellationKey,
                    layout
                ) {
                    if (liveCamera.locked) {
                        val activeTouches =
                            mutableMapOf<PointerId, Pair<Long, KeyDef>>()
                        try {
                            awaitEachGesture {
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { change ->
                                        if (change.pressed && change.id !in activeTouches) {
                                            currentPlacedKeys
                                                .firstOrNull {
                                                    it.rect.contains(change.position)
                                                }
                                                ?.let { placed ->
                                                    val token = PhysicalKeyTokens.next()
                                                    activeTouches[change.id] =
                                                        token to placed.keyDef
                                                    latestOnKeyDown(token, placed.keyDef)
                                                }
                                        } else if (!change.pressed) {
                                            activeTouches.remove(change.id)?.let {
                                                (token, keyDef) ->
                                                latestOnKeyUp(token, keyDef)
                                            }
                                        }
                                        change.consume()
                                    }
                                    pressedKeyIds = activeTouches.values
                                        .mapTo(mutableSetOf()) { it.second.id }
                                } while (event.changes.any { it.pressed })
                            }
                        } finally {
                            activeTouches.values.forEach { (token, keyDef) ->
                                latestOnKeyUp(token, keyDef)
                            }
                            activeTouches.clear()
                            pressedKeyIds = emptySet()
                        }
                    } else {
                        var flingJob: Job? = null
                        val pointerScope = CoroutineScope(currentCoroutineContext())
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            flingJob?.cancel()
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)
                            var gestureCamera = currentCamera
                            var usedMultiplePointers = false
                            var pointersPressed: Boolean

                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.size > 1) usedMultiplePointers = true
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val pan = event.calculatePan()
                                val zoom = event.calculateZoom()
                                if (pan != Offset.Zero || zoom != 1f) {
                                    gestureCamera =
                                        transformCamera(gestureCamera, centroid, pan, zoom)
                                    liveCamera = gestureCamera
                                }
                                if (!usedMultiplePointers && event.changes.size == 1) {
                                    val change = event.changes.first()
                                    velocityTracker.addPosition(
                                        change.uptimeMillis,
                                        change.position
                                    )
                                }
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                                pointersPressed = event.changes.any { it.pressed }
                            } while (pointersPressed)

                            var startedFling = false
                            if (!usedMultiplePointers) {
                                val velocity = velocityTracker.calculateVelocity()
                                if (
                                    hypot(velocity.x, velocity.y) >=
                                    minimumFlingVelocity
                                ) {
                                    startedFling = true
                                    flingJob = pointerScope.launch {
                                        val scroller = OverScroller(context).apply {
                                            fling(
                                                0,
                                                0,
                                                velocity.x.toInt(),
                                                velocity.y.toInt(),
                                                -1_000_000,
                                                1_000_000,
                                                -1_000_000,
                                                1_000_000
                                            )
                                        }
                                        var flingCamera = gestureCamera
                                        var previousX = 0
                                        var previousY = 0
                                        try {
                                            while (!scroller.isFinished) {
                                                withFrameNanos { }
                                                if (!scroller.computeScrollOffset()) break
                                                val deltaX = scroller.currX - previousX
                                                val deltaY = scroller.currY - previousY
                                                previousX = scroller.currX
                                                previousY = scroller.currY
                                                val next = transformCamera(
                                                    source = flingCamera,
                                                    centroid = Offset(
                                                        viewportWidth / 2f,
                                                        viewportHeight / 2f
                                                    ),
                                                    pan = Offset(
                                                        deltaX.toFloat(),
                                                        deltaY.toFloat()
                                                    ),
                                                    gestureZoom = 1f
                                                )
                                                val horizontalStopped =
                                                    deltaX == 0 ||
                                                        next.horizontalFraction ==
                                                        flingCamera.horizontalFraction
                                                val verticalStopped =
                                                    deltaY == 0 ||
                                                        next.verticalFraction ==
                                                        flingCamera.verticalFraction
                                                flingCamera = next
                                                liveCamera = flingCamera
                                                if (
                                                    horizontalStopped &&
                                                    verticalStopped
                                                ) {
                                                    scroller.abortAnimation()
                                                }
                                            }
                                        } finally {
                                            onCameraChange(flingCamera)
                                        }
                                    }
                                }
                            }
                            if (!startedFling) onCameraChange(gestureCamera)
                        }
                    }
                }
        ) {
            drawRect(Pocket6502Colors.Background)
            placedKeys.forEach { placed ->
                val active = placed.keyDef.action in activeActions
                val pressed = placed.keyDef.id in pressedKeyIds
                drawRoundRect(
                    color = if (pressed || active) {
                        Pocket6502Colors.ActiveFill
                    } else {
                        Pocket6502Colors.Panel
                    },
                    topLeft = placed.rect.topLeft,
                    size = placed.rect.size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx())
                )
                if (pressed) {
                    drawRoundRect(
                        color = Pocket6502Colors.Phosphor.copy(alpha = 0.18f),
                        topLeft = placed.rect.topLeft,
                        size = placed.rect.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                        style = Stroke(6.dp.toPx())
                    )
                }
                drawRoundRect(
                    color = if (pressed || active) {
                        Pocket6502Colors.Phosphor
                    } else {
                        Pocket6502Colors.PhosphorDim
                    },
                    topLeft = placed.rect.topLeft,
                    size = placed.rect.size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                    style = Stroke(if (pressed || active) 2.dp.toPx() else 1.dp.toPx())
                )
                drawIntoCanvas { canvas ->
                    val lit = pressed || active
                    val mainColor = if (lit) Pocket6502Colors.PhosphorBright.toArgb() else Pocket6502Colors.Phosphor.toArgb()
                    val shiftColor = if (lit) Pocket6502Colors.Phosphor.toArgb() else Pocket6502Colors.PhosphorDim.toArgb()
                    val baseText = placed.keyDef.text
                    val shiftText = ShiftLegends.shiftOf(baseText)
                    if (shiftText != null) {
                        val shiftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = shiftColor
                            textAlign = Paint.Align.CENTER
                            textSize = (keySize * 0.16f).coerceIn(7.sp.toPx(), 12.sp.toPx())
                            typeface = keyTypeface
                        }
                        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = mainColor
                            textAlign = Paint.Align.CENTER
                            textSize = (keySize * 0.24f).coerceIn(9.sp.toPx(), 16.sp.toPx())
                            typeface = keyTypeface
                        }
                        val topPad = placed.rect.height * 0.14f
                        val shiftY = placed.rect.top + topPad -
                            shiftPaint.ascent()
                        val baseY = placed.rect.bottom - placed.rect.height * 0.18f -
                            basePaint.descent()
                        canvas.nativeCanvas.drawText(
                            shiftText,
                            placed.rect.center.x,
                            shiftY,
                            shiftPaint
                        )
                        canvas.nativeCanvas.drawText(
                            baseText,
                            placed.rect.center.x,
                            baseY,
                            basePaint
                        )
                    } else {
                        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = mainColor
                            textAlign = Paint.Align.CENTER
                            textSize = (keySize * 0.27f).coerceIn(10.sp.toPx(), 18.sp.toPx())
                            typeface = keyTypeface
                        }
                        val textY = placed.rect.center.y -
                            (mainPaint.ascent() + mainPaint.descent()) / 2f
                        canvas.nativeCanvas.drawText(
                            baseText,
                            placed.rect.center.x,
                            textY,
                            mainPaint
                        )
                    }
                }
            }
        }

        val controlsAlignment = if (side == KeyboardViewportSide.LEFT) {
            Alignment.TopStart
        } else {
            Alignment.TopEnd
        }
        Row(
            modifier = Modifier
                .align(controlsAlignment)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!liveCamera.locked) {
                ViewportControlButton("FIT") {
                    updateAndCommitCamera(
                        liveCamera.copy(scale = 1f, verticalFraction = 0.5f)
                    )
                }
                ViewportControlButton("RST") {
                    updateAndCommitCamera(
                        KeyboardCameraConfig(
                            horizontalFraction = if (side == KeyboardViewportSide.LEFT) 0f else 1f,
                            locked = false
                        )
                    )
                }
            }
            // The left padlock is where the Split hint points.
            Box(if (side == KeyboardViewportSide.LEFT) Modifier.hintTarget(HintTarget.SPLIT_PADLOCK) else Modifier) {
                ViewportLockControl(locked = liveCamera.locked) {
                    updateAndCommitCamera(liveCamera.copy(locked = !liveCamera.locked))
                }
            }
        }
    }
}

@Composable
fun ViewportControlButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Pocket6502Colors.Panel)
            .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Pocket6502Colors.Phosphor,
            fontSize = 9.sp,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ViewportLockControl(locked: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Pocket6502Colors.Panel)
            .border(
                1.dp,
                if (locked) Pocket6502Colors.PhosphorDim else Pocket6502Colors.Amber,
                RoundedCornerShape(4.dp)
            )
            .phosphorClickable(onClick = onClick)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(18.dp)) {
            val iconColor = if (locked) Pocket6502Colors.Phosphor else Pocket6502Colors.Amber
            val strokeWidth = 2.dp.toPx()
            drawRoundRect(
                color = iconColor,
                topLeft = Offset(3.dp.toPx(), 8.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(12.dp.toPx(), 9.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                style = Stroke(width = strokeWidth)
            )
            if (locked) {
                drawArc(
                    color = iconColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(5.dp.toPx(), 2.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(8.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawLine(
                    color = iconColor,
                    start = Offset(5.dp.toPx(), 7.dp.toPx()),
                    end = Offset(5.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = iconColor,
                    start = Offset(13.dp.toPx(), 7.dp.toPx()),
                    end = Offset(13.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            } else {
                drawArc(
                    color = iconColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(8.dp.toPx(), 2.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(8.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawLine(
                    color = iconColor,
                    start = Offset(16.dp.toPx(), 7.dp.toPx()),
                    end = Offset(16.dp.toPx(), 10.dp.toPx()),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
