package com.pocket6502.custominput

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import kotlin.math.roundToInt

// The editor's canvas: a strip with its controls to drag, select, MOVE and resize.

/** MOVE: the selected group pulses with this half-period. */
private const val MOVE_PULSE_MS = 600
/** MOVE: how fast controls outside the group fade. */
private const val MOVE_DIM_MS = 150
@Composable
internal fun CustomEditStrip(
    side: CustomSide,
    profile: CustomInputProfile,
    onControlPositioned: (String, Rect) -> Unit,
    onUpdateControl: (CustomControl) -> Unit,
    onRemoveControl: (String) -> Unit,
    selectedControlId: String?,
    onSelectControl: (String?) -> Unit,
    onControlSettings: (String) -> Unit,
    /** Control (and D-pad segment) to light up right now, for the duplicate-key blink. */
    flash: Pair<String, DpadSector?>?,
    moveActive: Boolean,
    moveGroupIds: Set<String>,
    onToggleMoveControl: (String) -> Unit,
    onExitMoveMode: () -> Unit,
    onStartMoveGroupDrag: () -> Unit,
    onMoveGroupOffset: (Float, Float) -> Unit,
    onEditLabel: (String) -> Unit,
    centreWidthPx: Float,
    /** A settings panel is open: the strip is dimmed and ignores touches. */
    locked: Boolean = false,
    modifier: Modifier
) {
    var crossingControlId by remember { mutableStateOf<String?>(null) }
    var crossingOffsetUnits by remember { mutableStateOf(0f) }
    var crossingYUnits by remember { mutableStateOf(0f) }
    val latestProfile by rememberUpdatedState(profile)
    val latestOnUpdateControl by rememberUpdatedState(onUpdateControl)
    val latestOnRemoveControl by rememberUpdatedState(onRemoveControl)
    val latestOnSelectControl by rememberUpdatedState(onSelectControl)
    val latestSelectedControlId by rememberUpdatedState(selectedControlId)
    val latestMoveActive by rememberUpdatedState(moveActive)
    val latestOnToggleMoveControl by rememberUpdatedState(onToggleMoveControl)
    val latestOnExitMoveMode by rememberUpdatedState(onExitMoveMode)
    val latestOnStartMoveGroupDrag by rememberUpdatedState(onStartMoveGroupDrag)
    val latestOnMoveGroupOffset by rememberUpdatedState(onMoveGroupOffset)
    val latestOnEditLabel by rememberUpdatedState(onEditLabel)
    val latestLocked by rememberUpdatedState(locked)
    val pencilZonePx = with(LocalDensity.current) { 28.dp.toPx() }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    BoxWithConstraints(
        modifier = modifier
            .zIndex(if (crossingControlId != null) 2f else 0f)
            .background(if (moveActive) Pocket6502Colors.Panel.copy(alpha = 0.85f) else Pocket6502Colors.Panel)
            .border(
                width = if (moveActive) 2.dp else 1.dp,
                color = if (moveActive) Pocket6502Colors.Phosphor.copy(alpha = 0.6f) else Pocket6502Colors.ButtonHover
            )
            .pointerInput(side, moveActive) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Settings panel open: ignore this touch entirely.
                    if (latestLocked) return@awaitEachGesture
                    val unitPx = minOf(
                        size.width / latestProfile.widthUnits,
                        size.height / latestProfile.heightUnits
                    )
                    val contentWidthPx = latestProfile.widthUnits * unitPx
                    val contentHeightPx = latestProfile.heightUnits * unitPx
                    val originX = (size.width - contentWidthPx) / 2f
                    val originY = (size.height - contentHeightPx) / 2f

                    if (latestMoveActive) {
                        // ── MOVE MODE ──
                        // Find which control was touched (for tap-to-toggle)
                        val touchedControl = latestProfile.controls
                            .asReversed()
                            .firstOrNull { control ->
                                if (control.side != side) return@firstOrNull false
                                val left = originX + control.bounds.x * unitPx
                                val top = originY + control.bounds.y * unitPx
                                val right = left + control.bounds.width * unitPx
                                val bottom = top + control.bounds.height * unitPx
                                down.position.x in left..right &&
                                    down.position.y in top..bottom
                            }
                        var totalPan = Offset.Zero
                        var dragging = false
                        var cumulativeDxUnits = 0f
                        var cumulativeDyUnits = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedPointers = event.changes.count { it.pressed }
                            if (pressedPointers == 0) {
                                if (!dragging && touchedControl != null) {
                                    latestOnToggleMoveControl(touchedControl.id)
                                } else if (!dragging && touchedControl == null) {
                                    latestOnExitMoveMode()
                                }
                                break
                            }
                            // Ignore pinch in move mode
                            if (pressedPointers >= 2) {
                                event.changes.forEach(PointerInputChange::consume)
                                continue
                            }
                            val pan = event.calculatePan()
                            totalPan += pan
                            if (!dragging && totalPan.getDistance() < touchSlop) continue
                            if (!dragging) {
                                dragging = true
                                latestOnStartMoveGroupDrag()
                            }
                            event.changes.forEach(PointerInputChange::consume)
                            cumulativeDxUnits += pan.x / unitPx
                            cumulativeDyUnits += pan.y / unitPx
                            latestOnMoveGroupOffset(cumulativeDxUnits, cumulativeDyUnits)
                        }
                    } else {
                    // ── NORMAL MODE ──
                    val touchedControl = latestProfile.controls
                        .asReversed()
                        .firstOrNull { control ->
                            if (control.side != side) return@firstOrNull false
                            val left = originX + control.bounds.x * unitPx
                            val top = originY + control.bounds.y * unitPx
                            val right = left + control.bounds.width * unitPx
                            val bottom = top + control.bounds.height * unitPx
                            down.position.x in left..right &&
                                down.position.y in top..bottom
                        }
                    var dragBounds = touchedControl?.bounds
                    var cumulativeX = dragBounds?.x ?: 0f
                    var cumulativeY = dragBounds?.y ?: 0f
                    var totalPan = Offset.Zero
                    var dragging = false
                    var pendingDelete = false
                    var pendingTransfer: CustomControl? = null
                    var multiPointerGesture = false
                    var resizeControlId: String? = null
                    var resizeBounds: LogicalBounds? = null
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedPointers = event.changes.count { it.pressed }
                            if (pressedPointers == 0) {
                                if (pendingTransfer != null) {
                                    latestOnUpdateControl(pendingTransfer)
                                    latestOnSelectControl(pendingTransfer.id)
                                } else if (
                                    pendingDelete &&
                                    touchedControl != null &&
                                    event.changes.any { it.changedToUpIgnoreConsumed() }
                                ) {
                                    latestOnRemoveControl(touchedControl.id)
                                } else if (
                                    !multiPointerGesture &&
                                    !dragging &&
                                    touchedControl != null
                                ) {
                                    val keyLeft = originX + touchedControl.bounds.x * unitPx
                                    val keyTop = originY + touchedControl.bounds.y * unitPx
                                    val keyWidth = touchedControl.bounds.width * unitPx
                                    val keyHeight = touchedControl.bounds.height * unitPx
                                    val zone = minOf(
                                        pencilZonePx,
                                        minOf(keyWidth, keyHeight) * 0.6f
                                    )
                                    val onPencil =
                                        touchedControl.type == CustomControlType.KEY &&
                                            latestSelectedControlId == touchedControl.id &&
                                            down.position.x >= keyLeft + keyWidth - zone &&
                                            down.position.y <= keyTop + zone
                                    if (onPencil) {
                                        latestOnEditLabel(touchedControl.id)
                                    } else {
                                        latestOnSelectControl(
                                            if (latestSelectedControlId == touchedControl.id) {
                                                null
                                            } else {
                                                touchedControl.id
                                            }
                                        )
                                    }
                                }
                                break
                            }
                            if (pressedPointers >= 2) {
                                multiPointerGesture = true
                                pendingDelete = false
                                pendingTransfer = null
                                crossingOffsetUnits = 0f
                                crossingYUnits = 0f
                                crossingControlId = null
                                if (resizeControlId == null) {
                                    resizeControlId = latestSelectedControlId
                                        ?.takeIf { selectedId ->
                                            latestProfile.controls.any {
                                                it.id == selectedId && it.side == side
                                            }
                                        }
                                        ?: touchedControl?.id
                                    resizeControlId?.let(latestOnSelectControl)
                                }
                                val resizeControl = latestProfile.controls.firstOrNull {
                                    it.id == resizeControlId && it.side == side
                                } ?: continue
                                val current = resizeBounds ?: resizeControl.bounds
                                val zoom = event.calculateZoom()
                                if (!zoom.isFinite() || zoom == 1f) continue
                                event.changes.forEach(PointerInputChange::consume)
                                val minSize =
                                    if (resizeControl.type == CustomControlType.KEY) 2f else 3f
                                val maxSize =
                                    if (resizeControl.type == CustomControlType.KEY) 10f else 11f
                                val factor = zoom.coerceIn(0.8f, 1.2f)
                                val width =
                                    (current.width * factor).coerceIn(minSize, maxSize)
                                val height = if (
                                    resizeControl.type in setOf(
                                        CustomControlType.DPAD,
                                        CustomControlType.JOYSTICK,
                                        CustomControlType.PADDLE_BUTTON
                                    )
                                ) {
                                    width
                                } else {
                                    (current.height * factor).coerceIn(minSize, 8f)
                                }
                                val centreX = current.x + current.width / 2f
                                val centreY = current.y + current.height / 2f
                                resizeBounds = LogicalBounds(
                                    x = (centreX - width / 2f).coerceIn(
                                        0f,
                                        latestProfile.widthUnits - width
                                    ),
                                    y = (centreY - height / 2f).coerceIn(
                                        0f,
                                        latestProfile.heightUnits - height
                                    ),
                                    width = width,
                                    height = height
                                )
                                latestOnUpdateControl(
                                    resizeControl.copy(
                                        bounds = resizeBounds.snapped(latestProfile.snapUnits)
                                    )
                                )
                                continue
                            }
                            if (multiPointerGesture) continue
                            val control = touchedControl ?: continue
                            var current = dragBounds ?: control.bounds

                            val pan = event.calculatePan()
                            totalPan += pan
                            if (!dragging && totalPan.getDistance() < touchSlop) continue
                            if (!dragging) {
                                dragging = true
                                latestOnSelectControl(control.id)
                            }
                            event.changes.forEach(PointerInputChange::consume)
                            val dx = pan.x / unitPx
                            val dy = pan.y / unitPx
                            cumulativeX += dx
                            cumulativeY += dy
                            val rawY = cumulativeY.coerceIn(
                                0f,
                                latestProfile.heightUnits - current.height
                            )
                            val canvasGapUnits = (centreWidthPx + originX * 2f) / unitPx
                            val stripEdgeUnits = originX / unitPx
                            val controlCentreX = cumulativeX + current.width / 2f
                            val oppositeSide = when {
                                side == CustomSide.LEFT &&
                                    controlCentreX >=
                                    latestProfile.widthUnits + canvasGapUnits ->
                                    CustomSide.RIGHT
                                side == CustomSide.RIGHT &&
                                    controlCentreX <= -canvasGapUnits ->
                                    CustomSide.LEFT
                                else -> null
                            }
                            if (oppositeSide != null) {
                                val oppositeX = if (side == CustomSide.LEFT) {
                                    cumulativeX -
                                        latestProfile.widthUnits -
                                        canvasGapUnits
                                } else {
                                    cumulativeX +
                                        latestProfile.widthUnits +
                                        canvasGapUnits
                                }
                                pendingTransfer = control.copy(
                                    side = oppositeSide,
                                    bounds = LogicalBounds(
                                        x = oppositeX.coerceIn(
                                            0f,
                                            latestProfile.widthUnits - current.width
                                        ),
                                        y = rawY.coerceIn(
                                            0f,
                                            latestProfile.heightUnits - current.height
                                        ),
                                        width = current.width,
                                        height = current.height
                                    ).snapped(latestProfile.snapUnits)
                                )
                                pendingDelete = false
                                crossingOffsetUnits = cumulativeX - current.x
                                crossingYUnits = rawY
                                crossingControlId = control.id
                                continue
                            }
                            pendingTransfer = null
                            pendingDelete =
                                (
                                    side == CustomSide.LEFT &&
                                        controlCentreX >
                                        latestProfile.widthUnits + stripEdgeUnits
                                    ) ||
                                    (
                                        side == CustomSide.RIGHT &&
                                            controlCentreX < -stripEdgeUnits
                                        )
                            if (pendingDelete) {
                                crossingOffsetUnits = cumulativeX - current.x
                                crossingYUnits = rawY
                                crossingControlId = control.id
                                continue
                            }
                            crossingOffsetUnits = 0f
                            crossingYUnits = 0f
                            crossingControlId = null
                            current = LogicalBounds(
                                x = cumulativeX.coerceIn(
                                    0f,
                                    latestProfile.widthUnits - current.width
                                ),
                                y = rawY.coerceIn(
                                    0f,
                                    latestProfile.heightUnits - current.height
                                ),
                                width = current.width,
                                height = current.height
                            )
                            dragBounds = current
                            latestOnUpdateControl(
                                control.copy(
                                    bounds = current.snapped(latestProfile.snapUnits)
                                )
                            )
                        }
                    } finally {
                        crossingOffsetUnits = 0f
                        crossingYUnits = 0f
                        if (crossingControlId == touchedControl?.id) {
                            crossingControlId = null
                        }
                    }
                    } // end else (normal mode)
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val unitPx = minOf(
            widthPx / profile.widthUnits,
            heightPx / profile.heightUnits
        )
        val contentWidthPx = profile.widthUnits * unitPx
        val contentHeightPx = profile.heightUnits * unitPx
        val originX = (widthPx - contentWidthPx) / 2f
        val originY = (heightPx - contentHeightPx) / 2f

        // Continuous pulse while move mode is active
        val infiniteTransition = rememberInfiniteTransition(label = "movePulse")
        val pulseAlpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.55f,
            animationSpec = infiniteRepeatable(
                animation = tween(MOVE_PULSE_MS),
                repeatMode = RepeatMode.Reverse
            ),
            label = "movePulseAlpha"
        )

        profile.controls.filter { it.side == side }.forEach { control ->
            key(control.id) {
            val excluded = moveActive && (control.id !in moveGroupIds)
            val targetAlpha = if (excluded) 0.35f else 1f
            val dimAlpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(durationMillis = MOVE_DIM_MS),
                label = "moveGroupAlpha"
            )
            val controlAlpha = if (moveActive) dimAlpha * pulseAlpha else 1f
            val overflowXUnits =
                if (crossingControlId == control.id) crossingOffsetUnits else 0f
            val left = originX + (control.bounds.x + overflowXUnits) * unitPx
            val top = originY + control.bounds.y * unitPx
            val displayTop = if (crossingControlId == control.id) {
                originY + crossingYUnits * unitPx
            } else {
                top
            }
            val controlWidth = control.bounds.width * unitPx
            val controlHeight = control.bounds.height * unitPx
            val controlShape = when (control.type) {
                CustomControlType.JOYSTICK,
                CustomControlType.DPAD,
                CustomControlType.PADDLE_BUTTON -> CircleShape
                else -> RoundedCornerShape(6.dp)
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(left.roundToInt(), displayTop.roundToInt()) }
                    .size(
                        with(density) { controlWidth.toDp() },
                        with(density) { controlHeight.toDp() }
                    )
                    .alpha(controlAlpha)
                    .onGloballyPositioned { onControlPositioned(control.id, it.boundsInRoot()) }
                    .hintTarget(HintTarget.EDITOR_PLACED_CONTROL, enabled = control.id == profile.controls.firstOrNull()?.id)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(controlShape)
                        .border(
                            width = if (selectedControlId == control.id) 3.dp else 1.dp,
                            color = if (selectedControlId == control.id) Pocket6502Colors.Phosphor else Pocket6502Colors.Amber,
                            shape = controlShape
                        )
                ) {
                    EditControlVisual(
                        control = control,
                        selected = selectedControlId == control.id && !moveActive,
                        flashing = flash?.first == control.id,
                        flashSector = flash?.takeIf { it.first == control.id }?.second,
                        onClearDpadSector = { sector ->
                            latestOnUpdateControl(
                                control.copy(
                                    dpadAssignments = control.dpadAssignments + (sector to null)
                                )
                            )
                        },
                        onSettingsGear = {
                            onControlSettings(control.id)
                        }
                    )
                }
                // D-pad ⚙: in the square's corner, outside the circular clip
                // above (inside it, the corner would be cut off).
                if (control.type == CustomControlType.DPAD) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "D-pad settings",
                        tint = if (control.hasCustomCentre) Pocket6502Colors.Phosphor else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .background(Pocket6502Colors.ButtonActive, CircleShape)
                            .border(1.dp, Pocket6502Colors.Phosphor, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onControlSettings(control.id) }
                            )
                            .padding(3.dp)
                    )
                }
            }
            }
        }
        Text(
            text = side.name,
            color = Color.White.copy(alpha = 0.35f),
            fontFamily = Pocket6502FontFamily,
            fontSize = 9.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(3.dp)
        )
        if (moveActive) {
            Text(
                text = "MOVE",
                color = Pocket6502Colors.Phosphor,
                fontWeight = FontWeight.Bold,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(4.dp)
                    .background(
                        Color.Black.copy(alpha = 0.7f),
                        RoundedCornerShape(3.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        profile.controls.firstOrNull {
            it.id == selectedControlId && it.side == side
        }?.let { selected ->
            Text(
                text = "${selected.bounds.width} × ${selected.bounds.height}",
                color = Color.White,
                fontSize = 8.sp,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(Pocket6502Colors.Overlay, RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .zIndex(3f)
            )
        }
        // A settings panel is open: dim the strip and take every touch, so
        // nothing can be dragged or changed until DONE closes the panel.
        if (locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(10f)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                        }
                    }
            )
        }
    }
}

@Composable
private fun EditControlVisual(
    control: CustomControl,
    selected: Boolean = false,
    flashing: Boolean = false,
    flashSector: DpadSector? = null,
    onClearDpadSector: (DpadSector) -> Unit,
    onSettingsGear: () -> Unit = {}
) {
    when (control.type) {
        CustomControlType.KEY -> Box(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Pocket6502Colors.PanelRaised, RoundedCornerShape(5.dp))
            ) {
                KeyLabel(
                    text = control.text.ifBlank {
                        KeyActionRegistry.displayLabel(control.action.orEmpty())
                    },
                    color = Pocket6502Colors.Phosphor
                )
            }
            if (selected) {
                PencilBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .hintTarget(HintTarget.EDITOR_PENCIL)
                )
            }
            if (flashing) {
                Box(Modifier.fillMaxSize().background(Pocket6502Colors.Phosphor.copy(alpha = 0.45f)))
            }
        }
        CustomControlType.JOYSTICK -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .border(2.dp, Pocket6502Colors.Phosphor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(34.dp).background(Pocket6502Colors.ButtonActive, CircleShape))
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Joystick settings",
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.Center)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSettingsGear
                        )
                )
            }
        }
        CustomControlType.PADDLE_BUTTON ->
            ControlFace(
                fireLabel(control.buttonIndex ?: 0),
                circle = true
            )
        CustomControlType.DPAD -> {
            // Tapping an assigned slice clears it. Same slices as in the game.
            // The ⚙ is drawn by the caller, outside this circular clip.
            DpadFace(
                keys = control.dpadAssignments,
                activeSector = null,
                editing = true,
                flashSector = if (flashing) flashSector else null,
                customCentre = control.hasCustomCentre,
                modifier = Modifier.pointerInput(control.dpadAssignments) {
                    detectTapGestures { position ->
                        val sector = dpadSector(position, size.width, size.height, previous = null)
                        if (control.dpadAssignments[sector] != null) onClearDpadSector(sector)
                    }
                }
            )
        }
    }
}

internal fun keyUsage(profile: CustomInputProfile, action: String): String {
    fun used(side: CustomSide) = profile.controls.any { control ->
        control.side == side && (
            (control.type == CustomControlType.KEY && control.action == action) ||
                (control.type == CustomControlType.DPAD &&
                    action in control.dpadAssignments.values)
            )
    }
    return sideArrow(used(CustomSide.LEFT), used(CustomSide.RIGHT))
}

/** A palette tile's arrow: which strips it's on (← left, → right, ↔ both). */
internal fun sideArrow(left: Boolean, right: Boolean): String = when {
    left && right -> "↔"
    left -> "←"
    right -> "→"
    else -> ""
}

/** A palette tile's arrow on the strips: keys anywhere, one-of-a-kind controls where they are. */
internal fun stripUsage(profile: CustomInputProfile, template: PaletteTemplate): String =
    if (template is PaletteTemplate.Key) keyUsage(profile, template.keyDef.action)
    else primitiveUsage(profile, template)

/**
 * The strip control made from [template], for the one-of-a-kind ones (the
 * joystick and each fire button); null if it isn't on a strip, or if it
 * can be there more than once (keys, D-pads).
 */
internal fun placedControl(profile: CustomInputProfile, template: PaletteTemplate): CustomControl? =
    profile.controls.firstOrNull {
        when (template) {
            PaletteTemplate.Joystick -> it.type == CustomControlType.JOYSTICK
            is PaletteTemplate.Fire ->
                it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == template.index
            PaletteTemplate.Dpad, is PaletteTemplate.Key -> false
        }
    }

internal fun primitiveUsage(
    profile: CustomInputProfile,
    template: PaletteTemplate
): String {
    val control = placedControl(profile, template) ?: return ""
    return sideArrow(control.side == CustomSide.LEFT, control.side == CustomSide.RIGHT)
}

@Composable
private fun ControlFace(label: String, circle: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Pocket6502Colors.PanelRaised, if (circle) CircleShape else RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Pocket6502Colors.Phosphor,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp
        )
    }
}
