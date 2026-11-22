package com.rainbowdev.pocket.controls

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.design.LocalMachineTerms
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlin.math.abs
import kotlin.math.roundToInt

// The editor's CONTROLLER view: the side strips show the controller's fixed
// slots (CONTROLLER_INPUT_DESIGN.md, Part 6). The rules are in ControllerMapEdit.

/** What the CONTROLLER view's strips report back to the editor. */
internal class ControllerStripCallbacks(
    /** Where each slot is (root coordinates), for drops. */
    val onSlotPositioned: (ControllerSlot, Rect) -> Unit,
    /** Where a KEYS D-pad / stick face is, for drops onto a direction. */
    val onFacePositioned: (PadDirectional, Rect) -> Unit,
    val onTapSlot: (ControllerSlot) -> Unit,
    /** A direction on a KEYS face was tapped: remove its key. */
    val onTapDirection: (PadDirectional, DpadSector) -> Unit,
    /** A slot's value is being dragged off (root position), to clear it. */
    val onDragOutStart: (ControllerSlot, Offset) -> Unit,
    val onDragOut: (Offset) -> Unit,
    val onDragOutEnd: (Offset) -> Unit
)

@Composable
internal fun ControllerButtonStrip(
    left: Boolean,
    map: ControllerMap,
    /** The keyboard's fire buttons, named as it names them. */
    fire: FireButtons,
    /** The profile has no buttons of its own: the default shows greyed. */
    usingDefault: Boolean,
    marks: SlotMarks,
    callbacks: ControllerStripCallbacks,
    modifier: Modifier = Modifier
) {
    // Drawn like the controller, top to bottom: trigger, bumper, then the
    // D-pad and stick (left) or the face buttons and stick (right), then the
    // stick click and SELECT / START.
    Column(
        modifier = modifier
            .background(PocketTheme.colors.EditorBg)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .alpha(if (usingDefault) 0.55f else 1f),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        ButtonSlot(
            if (left) ControllerSlot.L2 else ControllerSlot.R2, SlotLook.TRIGGER, left,
            map, fire, marks, callbacks, Modifier.fillMaxWidth().height(30.dp)
        )
        ButtonSlot(
            if (left) ControllerSlot.L1 else ControllerSlot.R1, SlotLook.BUMPER, left,
            map, fire, marks, callbacks, Modifier.fillMaxWidth().height(24.dp)
        )
        if (left) {
            DirectionalSlot(ControllerSlot.DPAD, map, fire, marks, callbacks)
            DirectionalSlot(ControllerSlot.LEFT_STICK, map, fire, marks, callbacks)
        } else {
            FaceButtons(map, fire, marks, callbacks)
            DirectionalSlot(ControllerSlot.RIGHT_STICK, map, fire, marks, callbacks)
        }
        // The stick click sits under its stick; SELECT / START on the inside,
        // toward the middle of the controller.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val click = if (left) ControllerSlot.L3 else ControllerSlot.R3
            val menu = if (left) ControllerSlot.SELECT else ControllerSlot.START
            val order = if (left) listOf(click, menu) else listOf(menu, click)
            order.forEach { slot ->
                if (slot == click) {
                    ButtonSlot(slot, SlotLook.ROUND, left, map, fire, marks, callbacks, Modifier.size(38.dp))
                } else {
                    ButtonSlot(
                        slot, SlotLook.PILL, left, map, fire, marks, callbacks,
                        Modifier.size(width = 64.dp, height = 22.dp)
                    )
                }
            }
        }
    }
}

/**
 * How each slot is marked: [selected] (picked), [flash] (blinking, as a
 * duplicate key does), and [unpressable] (holding a key the profile's
 * keyboard can't press, [UnpressableKeys]).
 */
internal data class SlotMarks(
    val selected: ControllerSlot?,
    val flash: ControllerSlot?,
    val unpressable: Set<ControllerSlot>
)

@Composable
private fun SlotMarks.fill(slot: ControllerSlot): Color =
    if (flash == slot) PocketTheme.colors.ActiveFill else PocketTheme.colors.PanelRaised

/** Picked shows over not valid, which shows over plain. */
@Composable
private fun SlotMarks.outline(slot: ControllerSlot): Color = when (slot) {
    selected -> PocketTheme.colors.Phosphor
    in unpressable -> PocketTheme.colors.Error
    else -> PocketTheme.colors.PhosphorDim
}

private fun SlotMarks.outlineWidth(slot: ControllerSlot): Dp =
    if (slot == selected || slot in unpressable) 2.dp else 1.dp

/** How a button slot is drawn, after the real control. */
internal enum class SlotLook { TRIGGER, BUMPER, ROUND, PILL }

private fun SlotLook.shape(left: Boolean): Shape = when (this) {
    // A trigger's outer top corner is the round one, as on the controller.
    SlotLook.TRIGGER -> RoundedCornerShape(
        topStart = if (left) 18.dp else 6.dp,
        topEnd = if (left) 6.dp else 18.dp,
        bottomEnd = 4.dp,
        bottomStart = 4.dp
    )
    SlotLook.BUMPER, SlotLook.PILL -> RoundedCornerShape(percent = 50)
    SlotLook.ROUND -> CircleShape
}

/** Y / X / B / A as round buttons in a diamond (Xbox layout: Y on top, A at the bottom). */
@Composable
private fun FaceButtons(
    map: ControllerMap,
    fire: FireButtons,
    marks: SlotMarks,
    callbacks: ControllerStripCallbacks
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val d = minOf(maxWidth / 3.15f, 44.dp)
        val middle = maxWidth / 2
        Box(Modifier.fillMaxWidth().height(d * 2.7f)) {
            listOf(
                ControllerSlot.Y to (middle - d / 2 to 0.dp),
                ControllerSlot.X to (middle - d * 1.55f to d * 0.85f),
                ControllerSlot.B to (middle + d * 0.55f to d * 0.85f),
                ControllerSlot.A to (middle - d / 2 to d * 1.7f)
            ).forEach { (slot, at) ->
                ButtonSlot(
                    slot,
                    SlotLook.ROUND,
                    left = false,
                    map,
                    fire,
                    marks,
                    callbacks,
                    Modifier.offset(x = at.first, y = at.second).size(d)
                        .hintTarget(HintTarget.EDITOR_CONTROLLER_BUTTON, enabled = slot == ControllerSlot.A)
                )
            }
        }
    }
}

/**
 * A slot's tap and drag-off: a drag past the touch slop starts clearing it.
 * [canDrag]: it holds something to drag off; an empty slot only takes taps
 * (a drag on it does nothing).
 */
private fun Modifier.slotGestures(
    slot: ControllerSlot,
    callbacks: ControllerStripCallbacks,
    origin: () -> Offset,
    touchSlop: Float,
    canDrag: Boolean
): Modifier = pointerInput(slot, touchSlop, canDrag) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var total = Offset.Zero
        var dragging = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (dragging) callbacks.onDragOutEnd(origin() + change.position)
                else callbacks.onTapSlot(slot)
                break
            }
            total += change.positionChange()
            if (!dragging && (abs(total.x) > touchSlop || abs(total.y) > touchSlop)) {
                // Nothing to drag: not a tap either, so let it go.
                if (!canDrag) break
                dragging = true
                callbacks.onDragOutStart(slot, origin() + change.position)
            }
            if (dragging) {
                change.consume()
                callbacks.onDragOut(origin() + change.position)
            }
        }
    }
}

@Composable
private fun ButtonSlot(
    slot: ControllerSlot,
    look: SlotLook,
    left: Boolean,
    map: ControllerMap,
    fire: FireButtons,
    marks: SlotMarks,
    callbacks: ControllerStripCallbacks,
    modifier: Modifier
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val shape = look.shape(left)
    val value = ControllerMapEdit.slotText(map, slot, fire)
    val body = modifier
        .onGloballyPositioned {
            origin = it.positionInRoot()
            callbacks.onSlotPositioned(slot, it.boundsInRoot())
        }
        .clip(shape)
        .background(marks.fill(slot))
        .border(marks.outlineWidth(slot), marks.outline(slot), shape)
        .slotGestures(slot, callbacks, { origin }, touchSlop, canDrag = slot.button?.let { it in map.buttons } == true)
    if (look == SlotLook.ROUND) {
        // A round button: its name over what it does.
        Column(
            modifier = body,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SlotText(slot.label, PocketTheme.colors.Amber, 8)
            SlotText(value, PocketTheme.colors.PhosphorBright, 9)
        }
        return
    }
    Row(
        modifier = body.padding(horizontal = if (look == SlotLook.TRIGGER) 8.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SlotText(slot.label, PocketTheme.colors.Amber, 8)
        Spacer(Modifier.width(4.dp))
        SlotText(value, PocketTheme.colors.PhosphorBright, 10, Modifier.weight(1f), TextAlign.End)
    }
}

@Composable
private fun SlotText(
    text: String,
    color: Color,
    sizeSp: Int,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Center
) = Text(
    text,
    color = color,
    fontFamily = PocketTheme.fontFamily,
    fontSize = sizeSp.sp,
    fontWeight = FontWeight.Bold,
    textAlign = align,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Clip,
    modifier = modifier
)

/**
 * The D-pad (a cross) or a stick (a round well with its cap). Set to KEYS,
 * its directions take keys: the cross's arms and the corners between them,
 * or the slices of a stick's circle. The ⚙ (or its name, or its middle)
 * opens its settings. Only a JOYSTICK can be dragged off: a KEYBOARD one's
 * keys come off one direction at a time (tap it).
 */
@Composable
private fun ColumnScope.DirectionalSlot(
    slot: ControllerSlot,
    map: ControllerMap,
    fire: FireButtons,
    marks: SlotMarks,
    callbacks: ControllerStripCallbacks
) {
    val which = checkNotNull(slot.directional)
    val setting = map[which]
    val look = DirectionalLook(fill = marks.fill(slot), outline = marks.outline(slot), outlineWidth = marks.outlineWidth(slot))
    val keys = setting.mode == PadDirectionalMode.KEYS
    val cross = which == PadDirectional.DPAD
    var origin by remember { mutableStateOf(Offset.Zero) }
    var faceOrigin by remember { mutableStateOf(Offset.Zero) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val latest by rememberUpdatedState(callbacks)
    val canDrag = setting.mode == PadDirectionalMode.JOYSTICK
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .onGloballyPositioned { latest.onSlotPositioned(slot, it.boundsInRoot()) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { origin = it.positionInRoot() }
                .slotGestures(slot, callbacks, { origin }, touchSlop, canDrag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SlotText(slot.label, PocketTheme.colors.Amber, 8)
            Spacer(Modifier.width(4.dp))
            SlotText(ControllerMapEdit.slotText(map, slot, fire), PocketTheme.colors.PhosphorBright, 9, Modifier.weight(1f), TextAlign.End)
            Spacer(Modifier.width(4.dp))
            // The same ⚙ as the touch editor's D-pad: its settings.
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "${slot.label} settings",
                tint = Color.White,
                modifier = Modifier
                    .size(22.dp)
                    .hintTarget(HintTarget.EDITOR_CONTROLLER_GEAR, enabled = cross)
                    .background(PocketTheme.colors.ButtonActive, CircleShape)
                    .border(1.dp, PocketTheme.colors.Phosphor, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { latest.onTapSlot(slot) }
                    )
                    .padding(3.dp)
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            val gestures = if (keys) {
                Modifier.pointerInput(slot, setting.keys) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val sector = if (cross) {
                            crossSector(down.position, size.width, size.height)
                        } else {
                            dpadSector(down.position, size.width, size.height, previous = null)
                        }
                        waitForUpOrCancellation() ?: return@awaitEachGesture
                        if (sector == DpadSector.CENTRE) latest.onTapSlot(slot)
                        else latest.onTapDirection(which, sector)
                    }
                }
            } else {
                Modifier.slotGestures(slot, callbacks, { faceOrigin }, touchSlop, canDrag)
            }
            Box(
                Modifier
                    .size(side)
                    .onGloballyPositioned {
                        faceOrigin = it.positionInRoot()
                        latest.onFacePositioned(which, it.boundsInRoot())
                    }
                    .then(gestures)
            ) {
                when {
                    cross -> CrossFace(setting, look)
                    keys -> {
                        // The touch D-pad's round face is already a stick's shape.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    if (marks.flash == slot) PocketTheme.colors.ActiveFill else Color.Transparent,
                                    CircleShape
                                )
                                .border(look.outlineWidth, look.outline, CircleShape)
                        )
                        DpadFace(keys = setting.keys, activeSector = null, editing = true)
                    }
                    else -> StickWell(setting.mode, look)
                }
            }
        }
    }
}

private class DirectionalLook(val fill: Color, val outline: Color, val outlineWidth: Dp)

/** A stick that's the joystick or does nothing: its well and thumb cap. */
@Composable
private fun StickWell(mode: PadDirectionalMode, look: DirectionalLook) {
    val colors = PocketTheme.colors
    Canvas(Modifier.fillMaxSize().alpha(if (mode == PadDirectionalMode.NONE) 0.5f else 1f)) {
        val well = size.minDimension * 0.48f
        val cap = well * 0.58f
        drawCircle(look.fill, well, center)
        drawCircle(look.outline, well, center, style = Stroke(look.outlineWidth.toPx()))
        drawCircle(colors.Panel, cap, center)
        drawCircle(colors.PhosphorDim, cap, center, style = Stroke(1.dp.toPx()))
        // The cap's grip ring.
        drawCircle(
            colors.PhosphorDim.copy(alpha = 0.6f),
            cap * 0.7f,
            center,
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
        )
    }
}

/**
 * The D-pad as a cross on a 3 × 3 grid: the arms are up / down / left / right,
 * the corners between them the diagonals ([crossSector] reads the same grid).
 * Set to KEYS, each shows its key (or an arrow when it has none).
 */
@Composable
private fun CrossFace(setting: PadDirectionalMap, look: DirectionalLook) {
    val colors = PocketTheme.colors
    val keys = setting.mode == PadDirectionalMode.KEYS
    BoxWithConstraints(Modifier.fillMaxSize().alpha(if (setting.mode == PadDirectionalMode.NONE) 0.5f else 1f)) {
        val cell = minOf(maxWidth, maxHeight) / 3
        Canvas(Modifier.fillMaxSize()) {
            val a = size.minDimension / 3f
            val stroke = look.outlineWidth.toPx()
            val corner = CornerRadius(a * 0.22f)
            val across = Size(a * 3f, a)
            val down = Size(a, a * 3f)
            val acrossAt = Offset(0f, a)
            val downAt = Offset(a, 0f)
            // The two bars, outlined, then their insides painted over so
            // the outline is the cross's edge only.
            drawRoundRect(look.fill, acrossAt, across, corner)
            drawRoundRect(look.fill, downAt, down, corner)
            drawRoundRect(look.outline, acrossAt, across, corner, Stroke(stroke))
            drawRoundRect(look.outline, downAt, down, corner, Stroke(stroke))
            val inset = stroke
            drawRect(look.fill, Offset(inset, a + inset), Size(a * 3f - inset * 2, a - inset * 2))
            drawRect(look.fill, Offset(a + inset, inset), Size(a - inset * 2, a * 3f - inset * 2))
            if (keys) {
                CROSS_DIRECTIONS.forEach { spot ->
                    val sector = spot.sector
                    val at = Offset(spot.col * a, spot.row * a)
                    if (spot.diagonal) {
                        // A diagonal: a dashed target in the corner.
                        val pad = a * 0.14f
                        val box = Size(a - pad * 2, a - pad * 2)
                        if (setting.keys[sector] != null) {
                            drawRoundRect(colors.ActiveFill, at + Offset(pad, pad), box, CornerRadius(a * 0.2f))
                        }
                        drawRoundRect(
                            colors.PhosphorDim,
                            at + Offset(pad, pad),
                            box,
                            CornerRadius(a * 0.2f),
                            Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx())))
                        )
                    } else if (setting.keys[sector] != null) {
                        drawRect(colors.ActiveFill, at + Offset(inset, inset), Size(a - inset * 2, a - inset * 2))
                    }
                }
            }
            // The middle: tap it for the settings.
            drawCircle(colors.PhosphorDim, a * 0.28f, center, style = Stroke(1.dp.toPx()))
        }
        CROSS_DIRECTIONS.forEach { spot ->
            val sector = spot.sector
            val action = setting.keys[sector]
            val text = when {
                keys -> action?.let(KeyActionRegistry::displayLabel) ?: sectorGlyph(sector)
                !spot.diagonal && setting.mode == PadDirectionalMode.JOYSTICK -> sectorGlyph(sector)
                else -> ""
            }
            if (text.isEmpty()) return@forEach
            Box(
                Modifier.offset(x = cell * spot.col, y = cell * spot.row).size(cell),
                contentAlignment = Alignment.Center
            ) {
                SlotText(
                    text,
                    if (action != null) colors.PhosphorBright else Color.Gray,
                    if (action != null) 9 else 10
                )
            }
        }
    }
}

/** The D-pad cross's grid, row by row (see [CrossFace]). */
private val CROSS_GRID = listOf(
    listOf(DpadSector.NORTH_WEST, DpadSector.NORTH, DpadSector.NORTH_EAST),
    listOf(DpadSector.WEST, DpadSector.CENTRE, DpadSector.EAST),
    listOf(DpadSector.SOUTH_WEST, DpadSector.SOUTH, DpadSector.SOUTH_EAST)
)

/** One of the cross's eight directions and its cell in [CROSS_GRID]. */
private class CrossSpot(val row: Int, val col: Int, val sector: DpadSector) {
    /** A corner between two arms. */
    val diagonal: Boolean get() = row != 1 && col != 1
}

private val CROSS_DIRECTIONS: List<CrossSpot> = CROSS_GRID
    .flatMapIndexed { row, sectors -> sectors.mapIndexed { col, sector -> CrossSpot(row, col, sector) } }
    .filter { it.sector != DpadSector.CENTRE }

/** The direction under [position] on a D-pad cross [width] × [height]: its 3 × 3 grid. */
internal fun crossSector(position: Offset, width: Int, height: Int): DpadSector {
    val side = minOf(width, height).coerceAtLeast(1).toFloat()
    val a = side / 3f
    fun cell(v: Float) = (v / a).toInt().coerceIn(0, 2)
    return CROSS_GRID[cell(position.y)][cell(position.x)]
}

/**
 * The picked D-pad's or stick's settings, at the top of the palette (the
 * keys stay in view below): JOYSTICK / KEYBOARD / NOTHING, and a stick's
 * dead zone, sensitivity and feel when it's the joystick.
 */
@Composable
internal fun DirectionalSettingsSection(
    which: PadDirectional,
    map: ControllerMap,
    /** The joystick it drives: whether the D-pad and sticks share it. */
    joystick: JoystickKind,
    onModeChange: (PadDirectionalMode) -> Unit,
    onTune: (JoystickShape) -> Unit,
    /** With two or more connected, a JOYSTICK setting picks which one drives it. */
    connectedPads: List<ConnectedPad>,
    joystickDeviceId: Int?,
    onGiveJoystick: (deviceId: Int) -> Unit
) {
    val setting = map[which]
    val label = which.label
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp)
            .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(4.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "$label: WHAT IT DOES",
            color = PocketTheme.colors.Amber,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(
                PadDirectionalMode.JOYSTICK to "JOYSTICK",
                PadDirectionalMode.KEYS to "KEYBOARD",
                PadDirectionalMode.NONE to "NOTHING"
            ).forEach { (mode, label) ->
                PaletteButton(
                    label = label,
                    selected = setting.mode == mode,
                    onClick = { onModeChange(mode) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val side = if (ControllerSlot.of(which).left) "LEFT" else "RIGHT"
        val help = when (setting.mode) {
            PadDirectionalMode.JOYSTICK -> "DRIVES THE ${LocalMachineTerms.current.machine.uppercase()} JOYSTICK." +
                if (joystick == JoystickKind.ANALOGUE) " ONLY ONE OF THE D-PAD AND THE STICKS CAN DO THAT." else ""
            PadDirectionalMode.KEYS ->
                "DRAG A KEY FROM BELOW ONTO ONE OF THE $label'S ARROWS ON THE $side STRIP. " +
                    "TAP AN ARROW TO TAKE ITS KEY OFF."
            PadDirectionalMode.NONE -> "DOES NOTHING IN THE GAME."
        }
        Text(help, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 9.sp)
        if (setting.mode == PadDirectionalMode.JOYSTICK && connectedPads.size > 1) {
            // Two controllers: only one drives the Apple joystick (the others' sticks do nothing).
            Text(
                "WHICH CONTROLLER",
                color = PocketTheme.colors.Amber,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            connectedPads.forEach { pad ->
                PaletteButton(
                    label = pad.name.uppercase(),
                    selected = pad.id == joystickDeviceId,
                    onClick = { onGiveJoystick(pad.id) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (setting.mode == PadDirectionalMode.JOYSTICK && which != PadDirectional.DPAD) {
            JoystickTuning(setting.shape, onTune)
        }
    }
}

/**
 * The direction under [position] on [which]'s face at [rect]: the D-pad
 * cross's grid, or a stick's slices as the game's touch D-pad cuts them.
 */
internal fun faceSector(which: PadDirectional, rect: Rect, position: Offset): DpadSector {
    val local = position - rect.topLeft
    val width = rect.width.roundToInt()
    val height = rect.height.roundToInt()
    return if (which == PadDirectional.DPAD) crossSector(local, width, height)
    else dpadSector(local, width, height, previous = null)
}
