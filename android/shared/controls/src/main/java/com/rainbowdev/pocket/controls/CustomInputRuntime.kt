package com.rainbowdev.pocket.controls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.FireButton
import com.rainbowdev.pocket.core.JoystickState
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.MouseButtons
import com.rainbowdev.pocket.core.mouseButton
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.JoystickResponse
import com.rainbowdev.pocket.input.PhysicalKeyTokens
import com.rainbowdev.pocket.input.StickMove
import com.rainbowdev.pocket.input.TouchDial
import com.rainbowdev.pocket.input.TouchMouse
import com.rainbowdev.pocket.input.TouchpadFeel
import com.rainbowdev.pocket.input.Turbo
import com.rainbowdev.pocket.input.followTouchpad
import com.rainbowdev.pocket.input.rememberPictureTouchpad
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun CustomInputStrip(
    profile: CustomInputProfile,
    side: CustomSide,
    /** The profile's keyboard, whose fire and mouse buttons the controls press. */
    keyboard: KeyboardLayout,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long) -> Unit,
    /** A fire button pressed or let go, with its TURBO (null: off). */
    onPaddleButtonChange: (buttonMask: Int, source: String, pressed: Boolean, turbo: Turbo?) -> Unit,
    /** The stick moved: returns what that did, for its knob. */
    onPaddleAxesChange: (source: String, x: Float, y: Float) -> StickMove,
    onPaddleAxesRelease: (source: String) -> Unit,
    /** The machine's mouse, for touchpads and mouse buttons (only on machines with one). */
    touchMouse: TouchMouse,
    /** The machine's dial, for DIALs and PADDLE FIREs (only on machines with one). */
    touchDial: TouchDial,
    cancellationKey: Int,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .background(PocketTheme.colors.ButtonLabel)
            .border(1.dp, PocketTheme.colors.ButtonLabelDim)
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
        val hintedJoystickId = profile.controls.firstOrNull { it.settings is ControlSettings.Joystick }?.id
        val hintedTouchpadId = profile.controls.firstOrNull { it.settings is ControlSettings.Touchpad }?.id
        val hintedDialId = profile.controls.firstOrNull { it.settings == ControlSettings.Dial }?.id
        profile.controls.filter { it.side == side }.forEach { control ->
            val left = originX + control.bounds.x * unitPx
            val top = originY + control.bounds.y * unitPx
            val controlWidth = control.bounds.width * unitPx
            val controlHeight = control.bounds.height * unitPx
            val controlModifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(
                    with(density) { controlWidth.toDp() },
                    with(density) { controlHeight.toDp() }
                )
            when (val settings = control.settings) {
                is ControlSettings.Key -> RuntimeKey(
                    id = control.id,
                    key = settings,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                is ControlSettings.Dpad -> RuntimeDpad(
                    id = control.id,
                    dpad = settings,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                is ControlSettings.Joystick -> RuntimeJoystick(
                    source = "touch:${control.id}",
                    deadZone = settings.shape.deadZone,
                    sensitivity = settings.shape.sensitivity,
                    responseCurve = settings.shape.responseCurve,
                    onAxesChange = onPaddleAxesChange,
                    onAxesRelease = onPaddleAxesRelease,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier.hintTarget(HintTarget.STRIP_JOYSTICK, enabled = control.id == hintedJoystickId)
                )
                is ControlSettings.PaddleButton -> RuntimePaddleButton(
                    source = control.id,
                    button = keyboard.fireButtons[settings.index],
                    turbo = settings.turbo,
                    onPressedChange = onPaddleButtonChange,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                is ControlSettings.Touchpad -> RuntimeTouchpad(
                    label = checkNotNull(settings.type.label),
                    touch = touchMouse,
                    feel = settings.feel,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier.hintTarget(HintTarget.STRIP_TOUCHPAD, enabled = control.id == hintedTouchpadId)
                )
                is ControlSettings.MouseButton -> RuntimeMouseButton(
                    label = keyboard.mouseButton(settings.index),
                    held = MouseButtons.of(settings.index),
                    touch = touchMouse,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                ControlSettings.Dial -> RuntimeDial(
                    label = checkNotNull(settings.type.label),
                    touch = touchDial,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier.hintTarget(HintTarget.STRIP_DIAL, enabled = control.id == hintedDialId)
                )
                ControlSettings.DialFire -> RuntimeDialFire(
                    label = checkNotNull(settings.type.label),
                    touch = touchDial,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
            }
        }
    }
}

@Composable
private fun RuntimeKey(
    id: String,
    key: ControlSettings.Key,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val action = key.action
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)
    Box(
        modifier = modifier
            .pointerInput(id, key, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val token = PhysicalKeyTokens.next()
                    val keyDef = KeyDef(id, key.text, action = action)
                    pressed = true
                    latestOnKeyDown(token, keyDef)
                    try {
                        awaitEveryFingerUp()
                    } finally {
                        pressed = false
                        latestOnKeyUp(token)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        KeyFace(key.text.ifBlank { KeyActionRegistry.displayLabel(action) }, pressed)
    }
}

/** A key's face, lit while [pressed]: keys, touchpads and mouse buttons on the strips. */
@Composable
private fun KeyFace(label: String, pressed: Boolean) {
    val colors = PocketTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        val inset = if (pressed) 5.dp.toPx() else 3.dp.toPx()
        val topLeft = Offset(inset, inset)
        val faceSize = Size(
            (size.width - inset * 2f).coerceAtLeast(0f),
            (size.height - inset * 2f).coerceAtLeast(0f)
        )
        val corner = CornerRadius(7.dp.toPx())
        drawRoundRect(
            color = if (pressed) colors.ActiveFill else colors.Panel,
            topLeft = topLeft,
            size = faceSize,
            cornerRadius = corner
        )
        if (pressed) {
            drawRoundRect(
                color = colors.Phosphor.copy(alpha = 0.10f),
                topLeft = topLeft,
                size = faceSize,
                cornerRadius = corner,
                style = Stroke(10.dp.toPx())
            )
            drawRoundRect(
                color = colors.Phosphor.copy(alpha = 0.25f),
                topLeft = topLeft,
                size = faceSize,
                cornerRadius = corner,
                style = Stroke(5.dp.toPx())
            )
        }
        drawRoundRect(
            color = if (pressed) colors.Phosphor else colors.PhosphorDim,
            topLeft = topLeft,
            size = faceSize,
            cornerRadius = corner,
            style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
        )
    }
    KeyLabel(
        text = label,
        color = if (pressed) colors.PhosphorBright else colors.Phosphor.copy(alpha = 0.82f)
    )
}

/** The picture's touchpad gestures (PictureTouchpad) on a strip, moving with its own [feel]; lit while a finger is on it. */
@Composable
private fun RuntimeTouchpad(label: String, touch: TouchMouse, feel: TouchpadFeel, cancellationKey: Int, modifier: Modifier) {
    val pad = rememberPictureTouchpad(touch, feel)
    var touched by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(pad, cancellationKey) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    touched = true
                    try {
                        followTouchpad(pad, first)
                    } finally {
                        touched = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        KeyFace(label, touched)
    }
}

/** One of the mouse's buttons ([held]), down while a finger is on it (with a buzz); a hand of its own on the mouse. */
@Composable
private fun RuntimeMouseButton(label: String, held: MouseButtons, touch: TouchMouse, cancellationKey: Int, modifier: Modifier) {
    val hand = remember(touch.mouse) { touch.mouse.hand() }
    val latestBuzz by rememberUpdatedState(touch.buzz)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(hand, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    hand.sync()
                    hand.move(0, 0, held)
                    latestBuzz()
                    try {
                        awaitEveryFingerUp()
                    } finally {
                        pressed = false
                        hand.move(0, 0, MouseButtons.NONE)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        KeyFace(label, pressed)
    }
}

@Composable
private fun RuntimeDpad(
    id: String,
    dpad: ControlSettings.Dpad,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var activeSector by remember { mutableStateOf<DpadSector?>(null) }
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)
    Box(
        modifier = modifier
            .pointerInput(id, dpad, cancellationKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // The rules live in DpadGesture (unit tested); this only
                    // turns its events into key presses.
                    val gesture = DpadGesture(
                        dpad.assignments,
                        centreOnLift = dpad.centreOnLift,
                        centreOnSlide = dpad.centreOnSlide
                    )
                    var activePress: Pair<Long, KeyDef>? = null
                    fun apply(events: List<DpadGesture.Event>) {
                        events.forEach { event ->
                            when (event) {
                                is DpadGesture.Event.Press -> {
                                    val token = PhysicalKeyTokens.next()
                                    val keyDef = KeyDef(
                                        "$id-${event.sector.name}",
                                        event.action,
                                        action = event.action
                                    )
                                    activePress = token to keyDef
                                    latestOnKeyDown(token, keyDef)
                                }
                                DpadGesture.Event.Release -> {
                                    activePress?.let { (token, keyDef) ->
                                        latestOnKeyUp(token)
                                    }
                                    activePress = null
                                }
                                is DpadGesture.Event.Tap -> {
                                    val token = PhysicalKeyTokens.next()
                                    val keyDef = KeyDef(
                                        "$id-release",
                                        event.action,
                                        action = event.action
                                    )
                                    latestOnKeyDown(token, keyDef)
                                    latestOnKeyUp(token)
                                }
                            }
                        }
                        activeSector = gesture.lit
                    }
                    apply(
                        gesture.down(
                            dpadSector(down.position, size.width, size.height, previous = null)
                        )
                    )
                    var releasedNormally = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) break
                            if (!change.pressed) {
                                releasedNormally = change.changedToUpIgnoreConsumed()
                                break
                            }
                            change.consume()
                            apply(
                                gesture.move(
                                    dpadSector(
                                        change.position,
                                        size.width,
                                        size.height,
                                        previous = gesture.position
                                    )
                                )
                            )
                        }
                    } finally {
                        // Runs on lift and on cancel (e.g. the pad left the
                        // screen), so a key is never left held down.
                        apply(if (releasedNormally) gesture.up() else gesture.cancel())
                        activeSector = null
                    }
                }
            }
    ) {
        DpadFace(
            keys = dpad.assignments,
            activeSector = activeSector,
            editing = false,
            customCentre = dpad.hasCustomCentre
        )
    }
}

/**
 * The D-pad as drawn in the game and in the editor (same shape, same slices).
 * [editing]: empty slices show a gray direction hint and assigned slices get
 * a filled background, so you can see what's assigned.
 */
@Composable
internal fun DpadFace(
    keys: Map<DpadSector, String?>,
    activeSector: DpadSector?,
    editing: Boolean,
    modifier: Modifier = Modifier,
    /** Editor only: a segment lit up brightly (the duplicate-key blink). */
    flashSector: DpadSector? = null,
    /** Its centre settings were changed: a dashed ring says so. */
    customCentre: Boolean = false
) {
    val colors = PocketTheme.colors
    Box(modifier.fillMaxSize()) {
        val assigned = DpadSector.entries.filter { keys[it] != null }.toSet()
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.46f
            val center = this.center
            val centerRadius = radius * 0.30f
            val isActive = activeSector != null
            drawCircle(colors.Panel, radius, center)
            fun fillSlice(sector: DpadSector, color: Color = colors.ActiveFill) = drawArc(
                color = color,
                startAngle = dpadAngle(sector) - 22.5f,
                sweepAngle = 45f,
                useCenter = true,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f)
            )
            if (editing) assigned.filter { it != DpadSector.CENTRE }.forEach { fillSlice(it) }
            activeSector?.takeIf { it != DpadSector.CENTRE }?.let { fillSlice(it) }
            flashSector?.takeIf { it != DpadSector.CENTRE }?.let {
                fillSlice(it, colors.Phosphor.copy(alpha = 0.55f))
            }
            if (isActive) {
                drawCircle(
                    colors.Phosphor.copy(alpha = 0.10f),
                    radius,
                    center,
                    style = Stroke(10.dp.toPx())
                )
                drawCircle(
                    colors.Phosphor.copy(alpha = 0.25f),
                    radius,
                    center,
                    style = Stroke(5.dp.toPx())
                )
            }
            // Dividers sit between directions (22.5° either side of each),
            // so every segment you see is exactly one slice.
            repeat(8) { index ->
                val angle = Math.toRadians((index * 45.0) - 90.0 + 22.5)
                drawLine(
                    color = colors.PhosphorDim,
                    start = Offset(
                        center.x + cos(angle).toFloat() * centerRadius,
                        center.y + sin(angle).toFloat() * centerRadius
                    ),
                    end = Offset(
                        center.x + cos(angle).toFloat() * radius,
                        center.y + sin(angle).toFloat() * radius
                    ),
                    strokeWidth = 1.dp.toPx()
                )
            }
            drawCircle(
                color = if (
                    activeSector == DpadSector.CENTRE ||
                    (editing && DpadSector.CENTRE in assigned)
                ) {
                    colors.ActiveFill
                } else {
                    colors.Panel
                },
                radius = centerRadius,
                center = center
            )
            if (flashSector == DpadSector.CENTRE) {
                drawCircle(colors.Phosphor.copy(alpha = 0.55f), centerRadius, center)
            }
            if (activeSector == DpadSector.CENTRE) {
                drawCircle(
                    colors.Phosphor.copy(alpha = 0.18f),
                    centerRadius,
                    center,
                    style = Stroke(8.dp.toPx())
                )
            }
            drawCircle(
                color = if (activeSector == DpadSector.CENTRE) colors.Phosphor else colors.PhosphorDim,
                radius = centerRadius,
                center = center,
                style = Stroke(if (activeSector == DpadSector.CENTRE) 2.dp.toPx() else 1.dp.toPx())
            )
            // A dashed ring marks a pad whose centre settings were changed,
            // so it isn't mistaken for a normal one.
            if (customCentre) {
                drawCircle(
                    color = colors.Phosphor.copy(alpha = 0.8f),
                    radius = centerRadius + 4.dp.toPx(),
                    center = center,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 3.dp.toPx())
                        )
                    )
                )
            }
            drawCircle(
                color = if (isActive) colors.Phosphor else colors.PhosphorDim,
                radius = radius,
                center = center,
                style = Stroke(if (isActive) 2.dp.toPx() else 1.dp.toPx())
            )
        }
        // Each label sits in the middle of its slice, well inside the circle.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val radius = minOf(width, height) * 0.46f
            DpadSector.entries.forEach { sector ->
                val (dx, dy) = if (sector == DpadSector.CENTRE) {
                    0f to 0f
                } else {
                    val angle = Math.toRadians(dpadAngle(sector).toDouble())
                    val distance = radius * 0.65f
                    (cos(angle) * distance).toFloat() to (sin(angle) * distance).toFloat()
                }
                val action = keys[sector]
                Text(
                    text = action?.let(KeyActionRegistry::displayLabel)
                        ?: if (editing) sectorGlyph(sector) else "",
                    color = when {
                        action == null -> Color.Gray
                        activeSector == sector || editing -> colors.PhosphorBright
                        else -> colors.Phosphor.copy(alpha = 0.75f)
                    },
                    fontSize = 10.sp,
                    fontWeight = if (action != null) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.layout { measurable, outer ->
                        val placeable = measurable.measure(Constraints())
                        layout(outer.maxWidth, outer.maxHeight) {
                            placeable.place(
                                (width / 2f + dx - placeable.width / 2f).roundToInt(),
                                (height / 2f + dy - placeable.height / 2f).roundToInt()
                            )
                        }
                    }
                )
            }
        }
    }
}

/** A unit step towards [directions] (a diagonal's corner on the circle), y down; none when none is held. */
private fun towards(directions: JoystickState): Offset {
    fun way(plus: JoystickState, minus: JoystickState) =
        (if (directions.isHeld(plus)) 1f else 0f) - (if (directions.isHeld(minus)) 1f else 0f)
    val step = Offset(way(JoystickState.RIGHT, JoystickState.LEFT), way(JoystickState.DOWN, JoystickState.UP))
    return if (step == Offset.Zero) step else step / step.getDistance()
}

@Composable
private fun RuntimeJoystick(
    source: String,
    deadZone: Float,
    sensitivity: Float,
    responseCurve: Float,
    onAxesChange: (source: String, x: Float, y: Float) -> StickMove,
    onAxesRelease: (source: String) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    val colors = PocketTheme.colors
    var knob by remember { mutableStateOf(Offset.Zero) }
    // A digital joystick's knob sits in the direction it holds, not under the finger: what the machine gets.
    var move by remember { mutableStateOf<StickMove>(StickMove.AsPut) }
    var pressed by remember { mutableStateOf(false) }
    val latestOnAxesChange by rememberUpdatedState(onAxesChange)
    val latestOnAxesRelease by rememberUpdatedState(onAxesRelease)
    Box(
        modifier = modifier
            .pointerInput(source, deadZone, sensitivity, responseCurve, cancellationKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    fun update(position: Offset) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = position - center
                        val radius = minOf(size.width, size.height) * 0.5f
                        val distance = sqrt(delta.x * delta.x + delta.y * delta.y)
                        val clamped = if (distance > radius && distance > 0f) {
                            delta * (radius / distance)
                        } else {
                            delta
                        }
                        knob = clamped
                        val (x, y) = JoystickResponse.apply(
                            clamped.x / radius,
                            clamped.y / radius,
                            deadZone = deadZone,
                            sensitivity = sensitivity,
                            responseCurve = responseCurve
                        )
                        move = latestOnAxesChange(source, x, y)
                    }
                    update(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            update(change.position)
                        }
                    } finally {
                        pressed = false
                        knob = Offset.Zero
                        move = StickMove.AsPut
                        latestOnAxesRelease(source)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.46f
            val knobRadius = radius * 0.25f
            val center = this.center
            val renderedKnob = when (val now = move) {
                StickMove.AsPut -> knob
                is StickMove.Holds -> towards(now.directions) * (size.minDimension * 0.5f)
            } * 0.70f
            val knobCenter = center + renderedKnob
            drawCircle(colors.Panel, radius, center)
            drawCircle(
                colors.PhosphorDim.copy(alpha = 0.55f),
                radius * deadZone.coerceIn(0.05f, 0.95f),
                center,
                style = Stroke(1.dp.toPx())
            )
            if (pressed) {
                val angle = Math.toDegrees(
                    atan2(renderedKnob.y.toDouble(), renderedKnob.x.toDouble())
                ).toFloat()
                drawArc(
                    color = colors.Phosphor,
                    startAngle = angle - 22f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(2.dp.toPx())
                )
                drawCircle(
                    colors.Phosphor.copy(alpha = 0.10f),
                    radius,
                    center,
                    style = Stroke(10.dp.toPx())
                )
            }
            drawCircle(
                if (pressed) colors.Phosphor else colors.PhosphorDim,
                radius,
                center,
                style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
            )
            if (pressed) {
                drawCircle(
                    colors.Phosphor.copy(alpha = 0.18f),
                    knobRadius,
                    knobCenter,
                    style = Stroke(10.dp.toPx())
                )
            }
            drawCircle(
                if (pressed) colors.ActiveFill else colors.Panel,
                knobRadius,
                knobCenter
            )
            drawCircle(
                if (pressed) colors.Phosphor else colors.PhosphorDim,
                knobRadius,
                knobCenter,
                style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun RuntimePaddleButton(
    source: String,
    button: FireButton,
    turbo: Turbo?,
    onPressedChange: (buttonMask: Int, source: String, pressed: Boolean, turbo: Turbo?) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(button, turbo, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(button.held, source, true, turbo)
                    try {
                        awaitEveryFingerUp()
                    } finally {
                        pressed = false
                        onPressedChange(button.held, source, false, turbo)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        RoundButtonFace(button.label, pressed)
    }
}

/** The dial's fire, down while a finger is on it (with a buzz); a fire button of its own on the dial. */
@Composable
private fun RuntimeDialFire(label: String, touch: TouchDial, cancellationKey: Int, modifier: Modifier) {
    val button = remember(touch.dial) { touch.dial.fireButton() }
    val latestPress by rememberUpdatedState(touch.press)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(button, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    button.press(true)
                    latestPress()
                    try {
                        awaitEveryFingerUp()
                    } finally {
                        pressed = false
                        button.press(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        RoundButtonFace(label, pressed)
    }
}

/** A round fire button reading [label], lit while [pressed]. */
@Composable
private fun RoundButtonFace(label: String, pressed: Boolean) {
    val colors = PocketTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        val inset = if (pressed) 6.dp.toPx() else 3.dp.toPx()
        val topLeft = Offset(inset, inset)
        val faceSize = Size(
            (size.width - inset * 2f).coerceAtLeast(0f),
            (size.height - inset * 2f).coerceAtLeast(0f)
        )
        val corner = CornerRadius(faceSize.minDimension / 2f)
        drawRoundRect(
            if (pressed) colors.ActiveFill else colors.Panel,
            topLeft,
            faceSize,
            corner
        )
        if (pressed) {
            drawRoundRect(
                colors.Phosphor.copy(alpha = 0.10f),
                topLeft,
                faceSize,
                corner,
                style = Stroke(12.dp.toPx())
            )
            drawRoundRect(
                colors.Phosphor.copy(alpha = 0.25f),
                topLeft,
                faceSize,
                corner,
                style = Stroke(6.dp.toPx())
            )
        }
        drawRoundRect(
            if (pressed) colors.Phosphor else colors.PhosphorDim,
            topLeft,
            faceSize,
            corner,
            style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
        )
    }
    Text(
        text = label,
        color = if (pressed) colors.PhosphorBright else colors.Phosphor.copy(alpha = 0.82f),
        fontWeight = FontWeight.Bold,
        fontFamily = PocketTheme.fontFamily,
        fontSize = 10.sp,
        textAlign = TextAlign.Center
    )
}

/**
 * The machine's dial, turned by a finger going round it ([DialGesture]),
 * with a tick and a bump to feel; every DIAL shows where it's turned.
 */
@Composable
private fun RuntimeDial(label: String, touch: TouchDial, cancellationKey: Int, modifier: Modifier) {
    val turn by touch.dial.turn.collectAsState()
    val latestTouch by rememberUpdatedState(touch)
    var touched by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(touch.dial, cancellationKey) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    touched = true
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    val gesture = DialGesture(latestTouch.dial.turn.value, stillWithin = minOf(size.width, size.height) * DIAL_STILL_FRACTION)
                    fun follow(at: Offset) {
                        val now = latestTouch
                        when (gesture.move(at.x - centre.x, at.y - centre.y)) {
                            DialGesture.Feel.TICK -> now.tick()
                            DialGesture.Feel.STOP -> now.stop()
                            DialGesture.Feel.NONE -> Unit
                        }
                        now.dial.turnTo(gesture.turn)
                    }
                    try {
                        follow(first.position)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id }
                            if (change == null || !change.pressed) break
                            change.consume()
                            follow(change.position)
                        }
                    } finally {
                        touched = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        DialFace(turn, label, touched)
    }
}

/**
 * A knob turned to [turn] (0 to 1), its pointer going round [DialGesture.SWEEP_DEGREES]
 * with the gap at the bottom, where [label] sits: the middle points up, and
 * clockwise lowers it. Lit while [touched].
 */
@Composable
internal fun DialFace(turn: Float, label: String, touched: Boolean = false) {
    val colors = PocketTheme.colors
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val rim = minOf(maxWidth, maxHeight) / 2 - DIAL_RIM_INSET
        DialKnob(turn, touched, rim)
        // Inside the ring, so it shows wherever the dial is placed.
        Text(
            text = label,
            color = if (touched) colors.PhosphorBright else colors.Phosphor.copy(alpha = 0.82f),
            fontWeight = FontWeight.Bold,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.offset(y = rim * DIAL_LABEL_DROP)
        )
    }
}

/** [DialFace]'s ring of radius [rim], its arc and its pointer. */
@Composable
private fun DialKnob(turn: Float, touched: Boolean, rim: Dp) {
    val colors = PocketTheme.colors
    Canvas(Modifier.fillMaxSize()) {
        val radius = rim.toPx()
        val sweep = DialGesture.SWEEP_DEGREES.toFloat()
        val lowest = UP_DEGREES + sweep / 2f
        drawCircle(if (touched) colors.ActiveFill else colors.Panel, radius)
        drawArc(
            color = colors.PhosphorDim,
            startAngle = lowest - sweep,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = center - Offset(radius * 0.8f, radius * 0.8f),
            size = Size(radius * 1.6f, radius * 1.6f),
            style = Stroke(2.dp.toPx())
        )
        drawCircle(if (touched) colors.Phosphor else colors.PhosphorDim, radius, style = Stroke(if (touched) 2.dp.toPx() else 1.dp.toPx()))
        val pointing = Math.toRadians((lowest - turn * sweep).toDouble())
        val reach = Offset(cos(pointing).toFloat(), sin(pointing).toFloat())
        drawLine(
            color = if (touched) colors.PhosphorBright else colors.Phosphor,
            start = center + reach * (radius * 0.25f),
            end = center + reach * (radius * 0.8f),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/** Holds a button's touch, its moves taken, until every finger on it has lifted. */
private suspend fun AwaitPointerEventScope.awaitEveryFingerUp() {
    while (true) {
        val event = awaitPointerEvent()
        if (event.changes.none { it.pressed }) return
        event.changes.forEach(PointerInputChange::consume)
    }
}

/** Between a DIAL's edge and its ring. */
private val DIAL_RIM_INSET = 3.dp

/** How far below a DIAL's centre its label sits, as a share of the ring's radius: in the arc's gap, clear of the pointer at either end. */
private const val DIAL_LABEL_DROP = 0.72f

/** The screen angle that points up (Compose's angles go clockwise from the right). */
private const val UP_DEGREES = -90f

/** A finger this near a DIAL's centre, as a share of its size, turns nothing ([DialGesture]'s stillWithin). */
private const val DIAL_STILL_FRACTION = 0.15f

/**
 * Which part of a D-pad [size] wide/high a point falls in: the same slices the
 * game uses. [previous] keeps the current direction while sliding (pass null
 * for a single tap or drop).
 */
internal fun dpadSector(
    position: Offset,
    width: Int,
    height: Int,
    previous: DpadSector?
): DpadSector {
    val center = Offset(width / 2f, height / 2f)
    val delta = position - center
    val radius = minOf(width, height).coerceAtLeast(1) / 2f
    val distance = sqrt(delta.x * delta.x + delta.y * delta.y)
    val centerThreshold = radius * if (previous == DpadSector.CENTRE) 0.34f else 0.27f
    if (distance <= centerThreshold) return DpadSector.CENTRE

    val angle = (
        Math.toDegrees(atan2(delta.y.toDouble(), delta.x.toDouble())) + 360.0
        ) % 360.0
    if (previous != null && previous != DpadSector.CENTRE) {
        val previousAngle = dpadAngle(previous).toDouble().let {
            if (it < 0.0) it + 360.0 else it
        }
        val difference = abs(angle - previousAngle).let { minOf(it, 360.0 - it) }
        if (difference <= 27.5) return previous
    }
    val sectors = arrayOf(
        DpadSector.EAST,
        DpadSector.SOUTH_EAST,
        DpadSector.SOUTH,
        DpadSector.SOUTH_WEST,
        DpadSector.WEST,
        DpadSector.NORTH_WEST,
        DpadSector.NORTH,
        DpadSector.NORTH_EAST
    )
    return sectors[((angle + 22.5) / 45.0).toInt() % sectors.size]
}

private fun dpadAngle(sector: DpadSector): Float = when (sector) {
    DpadSector.NORTH -> -90f
    DpadSector.NORTH_EAST -> -45f
    DpadSector.EAST -> 0f
    DpadSector.SOUTH_EAST -> 45f
    DpadSector.SOUTH -> 90f
    DpadSector.SOUTH_WEST -> 135f
    DpadSector.WEST -> 180f
    DpadSector.NORTH_WEST -> 225f
    DpadSector.CENTRE -> 0f
}

internal fun sectorGlyph(sector: DpadSector) = when (sector) {
    DpadSector.NORTH_WEST -> "↖"
    DpadSector.NORTH -> "↑"
    DpadSector.NORTH_EAST -> "↗"
    DpadSector.WEST -> "←"
    DpadSector.CENTRE -> "●"
    DpadSector.EAST -> "→"
    DpadSector.SOUTH_WEST -> "↙"
    DpadSector.SOUTH -> "↓"
    DpadSector.SOUTH_EAST -> "↘"
}
