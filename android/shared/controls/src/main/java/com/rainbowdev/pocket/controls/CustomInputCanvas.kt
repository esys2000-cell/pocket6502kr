package com.rainbowdev.pocket.controls

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.rainbowdev.pocket.core.DialPort
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.mouseButton
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.TouchpadFeel
import kotlin.math.roundToInt

// The editor's canvas: a strip with its controls to drag, select, MOVE and resize.

/** MOVE: the selected group pulses with this half-period. */
private const val MOVE_PULSE_MS = 600
/** MOVE: how fast controls outside the group fade. */
private const val MOVE_DIM_MS = 150
/** Pinch: fingers closer than this in a direction don't resize that way. */
private val PINCH_MIN_SPREAD = 12.dp

/**
 * What the editor's strip shows about its controls: [selected] (picked: it
 * can be resized and renamed, and its size shows), [flash] (the duplicate-key
 * blink, and which D-pad slice), and [unpressable] (holding a key the
 * keyboard can't press, [UnpressableKeys]).
 */
internal data class ControlMarks(
    val selected: String?,
    val flash: Pair<String, DpadSector?>?,
    val unpressable: Set<String>
)

/** Picked shows over not valid, which shows over plain. */
private fun ControlMarks.borderWidth(id: String): Dp = when (id) {
    selected -> 3.dp
    in unpressable -> 2.dp
    else -> 1.dp
}

@Composable
private fun ControlMarks.borderColor(id: String): Color = when (id) {
    selected -> PocketTheme.colors.Phosphor
    in unpressable -> PocketTheme.colors.Error
    else -> PocketTheme.colors.Amber
}

@Composable
internal fun CustomEditStrip(
    side: CustomSide,
    profile: CustomInputProfile,
    /** The profile's keyboard, whose fire and mouse buttons the controls placed are named for. */
    keyboard: KeyboardLayout,
    onControlPositioned: (String, Rect) -> Unit,
    onUpdateControl: (CustomControl) -> Unit,
    onRemoveControl: (String) -> Unit,
    /** What the strip shows about its controls: which is picked, blinking, or not valid. */
    marks: ControlMarks,
    onSelectControl: (String?) -> Unit,
    onControlSettings: (String) -> Unit,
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
    val latestSelectedControlId by rememberUpdatedState(marks.selected)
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
            .background(if (moveActive) PocketTheme.colors.Panel.copy(alpha = 0.85f) else PocketTheme.colors.Panel)
            .border(
                width = if (moveActive) 2.dp else 1.dp,
                color = if (moveActive) PocketTheme.colors.Phosphor.copy(alpha = 0.6f) else PocketTheme.colors.ButtonHover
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
                                        touchedControl.settings is ControlSettings.Key &&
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
                                val fingers = event.changes.filter { it.pressed && it.previousPressed }
                                val next = current.pinched(
                                    type = resizeControl.type,
                                    zoom = event.calculateZoom(),
                                    stretch = pinchStretch(
                                        before = fingers.map { it.previousPosition },
                                        after = fingers.map { it.position },
                                        minSpreadPx = PINCH_MIN_SPREAD.toPx()
                                    ),
                                    canvasWidth = latestProfile.widthUnits,
                                    canvasHeight = latestProfile.heightUnits
                                )
                                if (next == current) continue
                                event.changes.forEach(PointerInputChange::consume)
                                resizeBounds = next
                                latestOnUpdateControl(
                                    resizeControl.copy(bounds = next.snapped(latestProfile.snapUnits))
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

        val hintedTouchpadId = profile.controls.firstOrNull { it.settings is ControlSettings.Touchpad }?.id
        val hintedFireId = profile.controls.firstOrNull { it.settings is ControlSettings.PaddleButton }?.id
        val hintedJoystickId = profile.controls.firstOrNull { it.settings is ControlSettings.Joystick }?.id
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
            val controlShape = if (control.type.round) CircleShape else RoundedCornerShape(6.dp)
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
                        .border(marks.borderWidth(control.id), marks.borderColor(control.id), controlShape)
                ) {
                    EditControlVisual(
                        settings = control.settings,
                        keyboard = keyboard,
                        selected = marks.selected == control.id && !moveActive,
                        flashing = marks.flash?.first == control.id,
                        flashSector = marks.flash?.takeIf { it.first == control.id }?.second,
                        onSettingsChange = { latestOnUpdateControl(control.copy(settings = it)) },
                        hinted = control.id == hintedFireId || control.id == hintedJoystickId,
                        onSettingsGear = {
                            onControlSettings(control.id)
                        }
                    )
                }
                // D-pad and touchpad ⚙: in the corner, outside the clip above
                // (inside the D-pad's circle, the corner would be cut off).
                // Green once its settings are changed from the defaults.
                val cornerSettings = when (val settings = control.settings) {
                    is ControlSettings.Dpad -> "D-pad settings" to settings.hasCustomCentre
                    is ControlSettings.Touchpad -> "Touchpad settings" to (settings.feel != TouchpadFeel.DEFAULT)
                    else -> null
                }
                cornerSettings?.let { (description, changed) ->
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = description,
                        tint = if (changed) PocketTheme.colors.Phosphor else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .background(PocketTheme.colors.ButtonActive, CircleShape)
                            .border(1.dp, PocketTheme.colors.Phosphor, CircleShape)
                            .hintTarget(HintTarget.EDITOR_TOUCHPAD_GEAR, enabled = control.id == hintedTouchpadId)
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
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(3.dp)
        )
        if (moveActive) {
            Text(
                text = "MOVE",
                color = PocketTheme.colors.Phosphor,
                fontWeight = FontWeight.Bold,
                fontFamily = PocketTheme.fontFamily,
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
            it.id == marks.selected && it.side == side
        }?.let { selected ->
            Text(
                text = "${selected.bounds.width} × ${selected.bounds.height}",
                color = Color.White,
                fontSize = 8.sp,
                fontFamily = PocketTheme.fontFamily,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(PocketTheme.colors.Overlay, RoundedCornerShape(3.dp))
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
    settings: ControlSettings,
    keyboard: KeyboardLayout,
    selected: Boolean = false,
    flashing: Boolean = false,
    flashSector: DpadSector? = null,
    onSettingsChange: (ControlSettings) -> Unit,
    /** Its ⚙ is the one the editor's hint for its kind points at (the first fire button's, the first joystick's). */
    hinted: Boolean = false,
    onSettingsGear: () -> Unit = {}
) {
    when (settings) {
        is ControlSettings.Key -> Box(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(5.dp))
            ) {
                KeyLabel(
                    text = settings.text.ifBlank { KeyActionRegistry.displayLabel(settings.action) },
                    color = PocketTheme.colors.Phosphor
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
                Box(Modifier.fillMaxSize().background(PocketTheme.colors.Phosphor.copy(alpha = 0.45f)))
            }
        }
        is ControlSettings.Joystick -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                JoystickFace(keyboard.joystick, settings.shape.deadZone, Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(PocketTheme.colors.ButtonActive, CircleShape)
                        .hintTarget(HintTarget.EDITOR_JOYSTICK_GEAR, enabled = hinted)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onSettingsGear
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Green once its settings are changed from the defaults, as the other ⚙s.
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Joystick settings",
                        tint = if (settings.shape != JoystickShape.DEFAULT) PocketTheme.colors.Phosphor else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        is ControlSettings.PaddleButton -> FireButtonFace(
            label = keyboard.fireButtons.label(settings.index),
            turbo = settings.turbo != null,
            hinted = hinted,
            onSettingsGear = onSettingsGear
        )
        is ControlSettings.Touchpad -> ControlFace(checkNotNull(settings.type.label))
        is ControlSettings.MouseButton -> ControlFace(keyboard.mouseButton(settings.index))
        ControlSettings.Dial -> DialFace(turn = DialPort.MIDDLE, label = checkNotNull(settings.type.label))
        ControlSettings.DialFire -> ControlFace(checkNotNull(settings.type.label), circle = true)
        is ControlSettings.Dpad -> {
            // Tapping an assigned slice clears it. Same slices as in the game.
            // The ⚙ is drawn by the caller, outside this circular clip.
            val latestSettings by rememberUpdatedState(settings)
            val latestOnSettingsChange by rememberUpdatedState(onSettingsChange)
            DpadFace(
                keys = settings.assignments,
                activeSector = null,
                editing = true,
                flashSector = if (flashing) flashSector else null,
                customCentre = settings.hasCustomCentre,
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures { position ->
                        val sector = dpadSector(position, size.width, size.height, previous = null)
                        val dpad = latestSettings
                        if (dpad.assignments[sector] != null) {
                            latestOnSettingsChange(dpad.copy(assignments = dpad.assignments + (sector to null)))
                        }
                    }
                }
            )
        }
    }
}

internal fun keyUsage(profile: CustomInputProfile, action: String): String {
    fun used(side: CustomSide) = profile.controls.any { control ->
        control.side == side && when (val settings = control.settings) {
            is ControlSettings.Key -> settings.action == action
            is ControlSettings.Dpad -> action in settings.assignments.values
            else -> false
        }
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

/** A palette tile's arrow on the strips: which strips have its key, its device control, or the one-of-a-kind control. */
internal fun stripUsage(profile: CustomInputProfile, template: PaletteTemplate): String = when (template) {
    is PaletteTemplate.Key -> keyUsage(profile, template.keyDef.action)
    is PaletteTemplate.Device -> {
        fun used(side: CustomSide) = profile.controls.any {
            it.side == side && it.type == template.type && it.settings.button == template.settings.button
        }
        sideArrow(used(CustomSide.LEFT), used(CustomSide.RIGHT))
    }
    else -> primitiveUsage(profile, template)
}

/**
 * The strip control made from [template], for the one-of-a-kind ones (the
 * joystick and each fire button); null if it isn't on a strip, or if it
 * can be there more than once (keys, D-pads, device controls).
 */
internal fun placedControl(profile: CustomInputProfile, template: PaletteTemplate): CustomControl? =
    profile.controls.firstOrNull {
        when (template) {
            PaletteTemplate.Joystick -> it.settings is ControlSettings.Joystick
            is PaletteTemplate.Fire -> it.settings == template.settings
            PaletteTemplate.Dpad, is PaletteTemplate.Key, is PaletteTemplate.Device -> false
        }
    }

internal fun primitiveUsage(
    profile: CustomInputProfile,
    template: PaletteTemplate
): String {
    val control = placedControl(profile, template) ?: return ""
    return sideArrow(control.side == CustomSide.LEFT, control.side == CustomSide.RIGHT)
}

/**
 * A fire button in the editor: its label over its ⚙ in the middle, as the
 * joystick's is, green with TURBO on. The gear shrinks with a small button.
 */
@Composable
private fun FireButtonFace(label: String, turbo: Boolean, hinted: Boolean, onSettingsGear: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketTheme.colors.PanelRaised, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val gear = minOf(FIRE_GEAR_SIZE, maxWidth * 0.4f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = PocketTheme.colors.Phosphor,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp
            )
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Fire button settings",
                tint = if (turbo) PocketTheme.colors.Phosphor else Color.White,
                modifier = Modifier
                    .size(gear)
                    .hintTarget(HintTarget.EDITOR_FIRE_GEAR, enabled = hinted)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSettingsGear
                    )
            )
        }
    }
}

private val FIRE_GEAR_SIZE = 18.dp

@Composable
private fun ControlFace(label: String, circle: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketTheme.colors.PanelRaised, if (circle) CircleShape else RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = PocketTheme.colors.Phosphor,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp
        )
    }
}
