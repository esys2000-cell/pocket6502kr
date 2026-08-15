package com.pocket6502.custominput

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.EmulatorBridge
import com.pocket6502.AppleKeyboardFamily
import com.pocket6502.Pocket6502FontFamily
import com.pocket6502.Pocket6502Colors
import com.pocket6502.KeyActionRegistry
import com.pocket6502.KeyDef
import com.pocket6502.PhysicalKeyTokens
import com.pocket6502.ViewportKeyboardLayout
import com.pocket6502.phosphorClickable
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val EditorBackground = Pocket6502Colors.Background
private val StripBackground = Pocket6502Colors.Panel
private val KeyBackground = Pocket6502Colors.PanelRaised
private val PressedBackground = Pocket6502Colors.ActiveFill
private val TerminalGreen = Pocket6502Colors.Phosphor
private val Amber = Pocket6502Colors.Amber
private val InvalidRed = Color(0xFF7A2929)
private val PhosphorGreen = Pocket6502Colors.Phosphor
private val PhosphorDim = Pocket6502Colors.PhosphorDim
private val PhosphorBlack = Pocket6502Colors.Panel
private val PhosphorPressedFill = Pocket6502Colors.ActiveFill

private sealed interface PaletteTemplate {
    val title: String

    data class Key(val keyDef: KeyDef) : PaletteTemplate {
        override val title =
            KeyActionRegistry.paletteLabel(keyDef.action, keyDef.text)
    }

    data object Dpad : PaletteTemplate { override val title = "D-PAD" }
    data object Joystick : PaletteTemplate { override val title = "JOYSTICK" }
    data object B0 : PaletteTemplate { override val title = "B0" }
    data object B1 : PaletteTemplate { override val title = "B1" }
    data object B01 : PaletteTemplate { override val title = "B0+B1" }
}
@Composable
fun CustomInputEditor(
    profile: CustomInputProfile,
    profileFamily: AppleKeyboardFamily,
    keyboardLayout: ViewportKeyboardLayout,
    errorMessage: String,
    saving: Boolean,
    sideWidth: Dp,
    centerWidth: Dp,
    onProfileChange: (CustomInputProfile) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EditorBackground)
    ) {
        val rootHeightPx = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val sideWidthPx = with(density) { sideWidth.toPx() }
        val centerWidthPx = with(density) { centerWidth.toPx() }
        val previewRadiusPx = with(density) { 28.dp.toPx() }
        val controlRects = remember { mutableStateMapOf<String, Rect>() }
        var draggedTemplate by remember { mutableStateOf<PaletteTemplate?>(null) }
        var dragPosition by remember { mutableStateOf(Offset.Zero) }
        var status by remember(errorMessage) { mutableStateOf(errorMessage) }
        var selectedControlId by remember { mutableStateOf<String?>(null) }
        val currentProfile by rememberUpdatedState(profile)
        val latestOnProfileChange by rememberUpdatedState(onProfileChange)

        fun updateControl(next: CustomControl) {
            val candidate = currentProfile.copy(
                controls = currentProfile.controls.map { if (it.id == next.id) next else it }
            )
            val errors = CustomInputValidator.validate(candidate, profileFamily)
            if (errors.isEmpty()) {
                status = ""
                latestOnProfileChange(candidate)
            } else {
                status = errors.first()
            }
        }

        fun removeControl(id: String) {
            controlRects.remove(id)
            if (selectedControlId == id) selectedControlId = null
            latestOnProfileChange(
                currentProfile.copy(
                    controls = currentProfile.controls.filterNot { it.id == id }
                )
            )
        }

        fun assignToDpad(template: PaletteTemplate.Key, position: Offset): Boolean {
            val target = currentProfile.controls.firstOrNull { control ->
                control.type == CustomControlType.DPAD &&
                    controlRects[control.id]?.contains(position) == true
            } ?: return false
            val rect = controlRects.getValue(target.id)
            val column = (((position.x - rect.left) / rect.width) * 3f)
                .toInt().coerceIn(0, 2)
            val row = (((position.y - rect.top) / rect.height) * 3f)
                .toInt().coerceIn(0, 2)
            val sector = DpadSector.fromCell(column, row)
            val candidate = target.copy(
                dpadAssignments = target.dpadAssignments + (sector to template.keyDef.action)
            )
            val proposedProfile = currentProfile.copy(
                controls = currentProfile.controls.map {
                    if (it.id == candidate.id) candidate else it
                }
            )
            val errors = CustomInputValidator.validate(proposedProfile, profileFamily)
            if (errors.isEmpty()) {
                status = ""
                latestOnProfileChange(proposedProfile)
            } else {
                status = errors.first()
            }
            return true
        }

        fun place(template: PaletteTemplate, position: Offset) {
            if (template is PaletteTemplate.Key && assignToDpad(template, position)) return
            val side = when {
                position.x < sideWidthPx -> CustomSide.LEFT
                position.x > sideWidthPx + centerWidthPx -> CustomSide.RIGHT
                else -> null
            }
            if (side == null) {
                status = "Drop controls onto a left or right strip"
                return
            }
            val localX = if (side == CustomSide.LEFT) {
                position.x
            } else {
                position.x - sideWidthPx - centerWidthPx
            }
            val (width, height) = when (template) {
                is PaletteTemplate.Key -> 4f to 3.5f
                PaletteTemplate.Dpad -> 9f to 9f
                PaletteTemplate.Joystick -> 9f to 9f
                PaletteTemplate.B0, PaletteTemplate.B1, PaletteTemplate.B01 -> 4f to 4f
            }
            val unitPx = minOf(
                sideWidthPx / currentProfile.widthUnits,
                rootHeightPx / currentProfile.heightUnits
            )
            val contentWidthPx = currentProfile.widthUnits * unitPx
            val contentHeightPx = currentProfile.heightUnits * unitPx
            val originX = (sideWidthPx - contentWidthPx) / 2f
            val originY = (rootHeightPx - contentHeightPx) / 2f
            val x = (
                (localX - originX) / unitPx - width / 2f
                ).coerceIn(0f, currentProfile.widthUnits - width)
            val y = (
                (position.y - originY) / unitPx - height / 2f
                ).coerceIn(0f, currentProfile.heightUnits - height)
            val control = when (template) {
                is PaletteTemplate.Key -> CustomControl(
                    type = CustomControlType.KEY,
                    side = side,
                    bounds = LogicalBounds(x, y, width, height)
                        .snapped(currentProfile.snapUnits),
                    text = template.title,
                    action = template.keyDef.action
                )
                PaletteTemplate.Dpad -> CustomControl(
                    type = CustomControlType.DPAD,
                    side = side,
                    bounds = LogicalBounds(x, y, width, height)
                        .snapped(currentProfile.snapUnits),
                    dpadAssignments = DpadSector.entries.associateWith { null }
                )
                PaletteTemplate.Joystick -> CustomControl(
                    type = CustomControlType.JOYSTICK,
                    side = side,
                    bounds = LogicalBounds(x, y, width, height)
                        .snapped(currentProfile.snapUnits)
                )
                PaletteTemplate.B0, PaletteTemplate.B1, PaletteTemplate.B01 -> CustomControl(
                    type = CustomControlType.PADDLE_BUTTON,
                    side = side,
                    bounds = LogicalBounds(x, y, width, height)
                        .snapped(currentProfile.snapUnits),
                    buttonIndex = when (template) {
                        PaletteTemplate.B0 -> 0
                        PaletteTemplate.B1 -> 1
                        PaletteTemplate.B01 -> 2
                        else -> error("Unexpected paddle template")
                    }
                )
            }
            val candidate = currentProfile.copy(controls = currentProfile.controls + control)
            val errors = CustomInputValidator.validate(candidate, profileFamily)
            if (errors.isEmpty()) {
                status = ""
                latestOnProfileChange(candidate)
                selectedControlId = control.id
            } else {
                status = errors.first()
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            CustomEditStrip(
                side = CustomSide.LEFT,
                profile = profile,
                onControlPositioned = { id, rect -> controlRects[id] = rect },
                onUpdateControl = { updateControl(it) },
                onRemoveControl = { removeControl(it) },
                selectedControlId = selectedControlId,
                onSelectControl = { selectedControlId = it },
                centreWidthPx = centerWidthPx,
                modifier = Modifier
                    .width(sideWidth)
                    .fillMaxHeight()
            )
            val selectedJoystick = profile.controls.firstOrNull {
                it.id == selectedControlId && it.type == CustomControlType.JOYSTICK
            }
            val lastJoystick = remember { mutableStateOf(selectedJoystick) }
            if (selectedJoystick != null) lastJoystick.value = selectedJoystick
            Box(
                modifier = Modifier
                    .width(centerWidth)
                    .fillMaxHeight()
            ) {
                CustomPalette(
                    profile = profile,
                    profileFamily = profileFamily,
                    keyboardLayout = keyboardLayout,
                    status = status,
                    onDragStart = { template, position ->
                        draggedTemplate = template
                        dragPosition = position
                    },
                    onDrag = { position -> dragPosition = position },
                    onDrop = { position ->
                        draggedTemplate?.let { place(it, position) }
                        draggedTemplate = null
                    },
                    onDragCancel = { draggedTemplate = null },
                    onSave = onSave,
                    onCancel = onCancel,
                    saving = saving,
                    modifier = Modifier.fillMaxSize()
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedJoystick != null,
                    enter = slideInVertically(initialOffsetY = { -it }),
                    exit = slideOutVertically(targetOffsetY = { -it })
                ) {
                    lastJoystick.value?.let { joystick ->
                        JoystickSettingsPanel(
                            control = joystick,
                            onControlChange = { updateControl(it) },
                            onDone = { selectedControlId = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            CustomEditStrip(
                side = CustomSide.RIGHT,
                profile = profile,
                onControlPositioned = { id, rect -> controlRects[id] = rect },
                onUpdateControl = { updateControl(it) },
                onRemoveControl = { removeControl(it) },
                selectedControlId = selectedControlId,
                onSelectControl = { selectedControlId = it },
                centreWidthPx = centerWidthPx,
                modifier = Modifier
                    .width(sideWidth)
                    .fillMaxHeight()
            )
        }

        draggedTemplate?.let { template ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragPosition.x - previewRadiusPx).roundToInt(),
                            (dragPosition.y - previewRadiusPx).roundToInt()
                        )
                    }
                    .size(56.dp)
                    .background(Amber.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = template.title,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 11.sp
                )
            }
        }
    }
}
@Composable
private fun CustomPalette(
    profile: CustomInputProfile,
    profileFamily: AppleKeyboardFamily,
    keyboardLayout: ViewportKeyboardLayout,
    status: String,
    onDragStart: (PaletteTemplate, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    saving: Boolean,
    modifier: Modifier
) {
    val (regularKeys, specialKeys) = remember(keyboardLayout) {
        val sortedKeys = keyboardLayout.keys
            .map { it.keyDef }
            .filter { it.action != "NONE" }
            .distinctBy { it.action }
            .sortedWith(
                compareBy<KeyDef> {
                    KeyActionRegistry.paletteLabel(it.action, it.text).uppercase()
                }.thenBy { it.action }
            )
        sortedKeys.partition {
            KeyActionRegistry.metadata(it.action)?.belongsInSpecialPalette == false
        }
    }
    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${profile.name}  ·  ${profileFamily.editorLabel()}",
                color = TerminalGreen,
                fontWeight = FontWeight.Bold,
                fontFamily = Pocket6502FontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            EditorButton(label = "CANCEL", enabled = !saving, onClick = onCancel)
            Spacer(Modifier.width(5.dp))
            EditorButton(
                label = if (saving) "SAVING" else "SAVE",
                enabled = !saving,
                onClick = onSave
            )
        }
        if (status.isNotBlank()) {
            Text(
                text = status,
                color = Color(0xFFFF7777),
                fontSize = 10.sp,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF301515))
                    .padding(4.dp)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "DRAG CONTROLS LEFT OR RIGHT",
                color = Color.White,
                fontSize = 10.sp,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            val primitives = listOf(
                PaletteTemplate.Dpad,
                PaletteTemplate.Joystick,
                PaletteTemplate.B0,
                PaletteTemplate.B1,
                PaletteTemplate.B01
            )
            primitives.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    row.forEach { template ->
                        val available = when (template) {
                            PaletteTemplate.Dpad -> true
                            PaletteTemplate.Joystick ->
                                profile.controls.none { it.type == CustomControlType.JOYSTICK }
                            PaletteTemplate.B0 ->
                                profile.controls.none {
                                    it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 0
                                }
                            PaletteTemplate.B1 ->
                                profile.controls.none {
                                    it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 1
                                }
                            PaletteTemplate.B01 ->
                                profile.controls.none {
                                    it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 2
                                }
                            is PaletteTemplate.Key -> true
                        }
                        PaletteTile(
                            template = template,
                            enabled = available,
                            usage = primitiveUsage(profile, template),
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDrop = onDrop,
                            onDragCancel = onDragCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
            Text(
                text = "KEYS",
                color = TerminalGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier.padding(vertical = 5.dp)
            )
            regularKeys.chunked(8).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { key ->
                        val template = PaletteTemplate.Key(key)
                        PaletteTile(
                            template = template,
                            enabled = true,
                            usage = keyUsage(profile, key.action),
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDrop = onDrop,
                            onDragCancel = onDragCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = "SPECIAL KEYS",
                color = TerminalGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier.padding(vertical = 5.dp)
            )
            specialKeys.chunked(8).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    row.forEach { key ->
                        val template = PaletteTemplate.Key(key)
                        PaletteTile(
                            template = template,
                            enabled = true,
                            usage = keyUsage(profile, key.action),
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDrop = onDrop,
                            onDragCancel = onDragCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

private fun AppleKeyboardFamily.editorLabel(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "APPLE II"
    AppleKeyboardFamily.APPLE_IIE -> "APPLE IIe"
}
@Composable
private fun PaletteTile(
    template: PaletteTemplate,
    enabled: Boolean,
    usage: String,
    onDragStart: (PaletteTemplate, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier
) {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDrop by rememberUpdatedState(onDrop)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    Box(
        modifier = modifier
            .height(42.dp)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
            .background(
                if (enabled) KeyBackground else Color(0xFF161616),
                RoundedCornerShape(5.dp)
            )
            .border(1.dp, if (enabled) Color(0xFF52625A) else Color.DarkGray, RoundedCornerShape(5.dp))
            .pointerInput(template, enabled, touchSlop) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var total = Offset.Zero
                    var dragging = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            if (dragging) latestOnDragCancel()
                            break
                        }
                        if (!change.pressed) {
                            if (dragging) {
                                if (change.changedToUpIgnoreConsumed()) {
                                    latestOnDrop(rootOrigin + change.position)
                                } else {
                                    latestOnDragCancel()
                                }
                            }
                            break
                        }
                        val delta = change.positionChange()
                        total += delta
                        if (
                            !dragging &&
                            abs(total.x) > touchSlop &&
                            abs(total.x) > abs(total.y) * 1.15f
                        ) {
                            dragging = true
                            latestOnDragStart(template, rootOrigin + change.position)
                        }
                        if (dragging) {
                            change.consume()
                            latestOnDrag(rootOrigin + change.position)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = template.title,
            color = if (enabled) Color.White else Color.DarkGray,
            textAlign = TextAlign.Center,
            fontSize = 10.sp,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold
        )
        if (usage.isNotBlank()) {
            Text(
                text = usage,
                color = Amber,
                fontSize = 7.sp,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
            )
        }
    }
}

@Composable
private fun CustomEditStrip(
    side: CustomSide,
    profile: CustomInputProfile,
    onControlPositioned: (String, Rect) -> Unit,
    onUpdateControl: (CustomControl) -> Unit,
    onRemoveControl: (String) -> Unit,
    selectedControlId: String?,
    onSelectControl: (String?) -> Unit,
    centreWidthPx: Float,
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
    val touchSlop = LocalViewConfiguration.current.touchSlop
    BoxWithConstraints(
        modifier = modifier
            .zIndex(if (crossingControlId != null) 2f else 0f)
            .background(StripBackground)
            .border(1.dp, Color(0xFF3F5549))
            .pointerInput(side) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val unitPx = minOf(
                        size.width / latestProfile.widthUnits,
                        size.height / latestProfile.heightUnits
                    )
                    val contentWidthPx = latestProfile.widthUnits * unitPx
                    val contentHeightPx = latestProfile.heightUnits * unitPx
                    val originX = (size.width - contentWidthPx) / 2f
                    val originY = (size.height - contentHeightPx) / 2f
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
                                    latestOnSelectControl(
                                        if (latestSelectedControlId == touchedControl.id) {
                                            null
                                        } else {
                                            touchedControl.id
                                        }
                                    )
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
        profile.controls.filter { it.side == side }.forEach { control ->
            key(control.id) {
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
                    .onGloballyPositioned { onControlPositioned(control.id, it.boundsInRoot()) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(controlShape)
                        .border(
                            width = if (selectedControlId == control.id) 3.dp else 1.dp,
                            color = if (selectedControlId == control.id) TerminalGreen else Amber,
                            shape = controlShape
                        )
                ) {
                    EditControlVisual(
                        control = control,
                        onClearDpadSector = { sector ->
                            latestOnUpdateControl(
                                control.copy(
                                    dpadAssignments = control.dpadAssignments + (sector to null)
                                )
                            )
                        }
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
                    .background(Color(0xCC000000), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .zIndex(3f)
            )
        }
    }
}

@Composable
private fun EditControlVisual(
    control: CustomControl,
    onClearDpadSector: (DpadSector) -> Unit
) {
    when (control.type) {
        CustomControlType.KEY -> ControlFace(control.text.ifBlank { control.action.orEmpty() })
        CustomControlType.JOYSTICK -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .border(2.dp, TerminalGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(34.dp).background(Color(0xFF496358), CircleShape))
            }
        }
        CustomControlType.PADDLE_BUTTON ->
            ControlFace(
                if (control.buttonIndex == 2) "B0+B1" else "B${control.buttonIndex}",
                circle = true
            )
        CustomControlType.DPAD -> {
            Column(Modifier.fillMaxSize()) {
                DpadSector.entries.chunked(3).forEach { row ->
                    Row(Modifier.weight(1f)) {
                        row.forEach { sector ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .border(0.5.dp, Color(0xFF58635D))
                                    .phosphorClickable {
                                        if (control.dpadAssignments[sector] != null) {
                                            onClearDpadSector(sector)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = control.dpadAssignments[sector] ?: sectorGlyph(sector),
                                    color = if (
                                        control.dpadAssignments[sector] == null
                                    ) Color.Gray else TerminalGreen,
                                    fontSize = 8.sp,
                                    fontFamily = Pocket6502FontFamily,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CustomInputStrip(
    profile: CustomInputProfile,
    side: CustomSide,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    onPaddleButtonChange: (buttonMask: Int, source: String, pressed: Boolean) -> Unit,
    cancellationKey: Int,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .background(Color(0xFF191812))
            .border(1.dp, Color(0xFF4D483B))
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
            when (control.type) {
                CustomControlType.KEY -> RuntimeKey(
                    control = control,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                CustomControlType.DPAD -> RuntimeDpad(
                    control = control,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                CustomControlType.JOYSTICK -> RuntimeJoystick(
                    deadZone = control.deadZone,
                    sensitivity = control.sensitivity,
                    responseCurve = control.responseCurve,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
                CustomControlType.PADDLE_BUTTON -> RuntimePaddleButton(
                    source = control.id,
                    buttonIndex = control.buttonIndex ?: 0,
                    onPressedChange = onPaddleButtonChange,
                    cancellationKey = cancellationKey,
                    modifier = controlModifier
                )
            }
        }
    }
}

@Composable
private fun RuntimeKey(
    control: CustomControl,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val action = control.action ?: return
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)
    Box(
        modifier = modifier
            .pointerInput(control.id, action, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val token = PhysicalKeyTokens.next()
                    val keyDef = KeyDef(control.id, control.text, action = action)
                    pressed = true
                    latestOnKeyDown(token, keyDef)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            event.changes.forEach(PointerInputChange::consume)
                        }
                    } finally {
                        pressed = false
                        latestOnKeyUp(token, keyDef)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = if (pressed) 5.dp.toPx() else 3.dp.toPx()
            val topLeft = Offset(inset, inset)
            val faceSize = Size(
                (size.width - inset * 2f).coerceAtLeast(0f),
                (size.height - inset * 2f).coerceAtLeast(0f)
            )
            val corner = CornerRadius(7.dp.toPx())
            drawRoundRect(
                color = if (pressed) PhosphorPressedFill else PhosphorBlack,
                topLeft = topLeft,
                size = faceSize,
                cornerRadius = corner
            )
            if (pressed) {
                drawRoundRect(
                    color = PhosphorGreen.copy(alpha = 0.10f),
                    topLeft = topLeft,
                    size = faceSize,
                    cornerRadius = corner,
                    style = Stroke(10.dp.toPx())
                )
                drawRoundRect(
                    color = PhosphorGreen.copy(alpha = 0.25f),
                    topLeft = topLeft,
                    size = faceSize,
                    cornerRadius = corner,
                    style = Stroke(5.dp.toPx())
                )
            }
            drawRoundRect(
                color = if (pressed) PhosphorGreen else PhosphorDim,
                topLeft = topLeft,
                size = faceSize,
                cornerRadius = corner,
                style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
            )
        }
        Text(
            text = control.text.ifBlank { action },
            color = if (pressed) Color(0xFFE3FFE5) else PhosphorGreen.copy(alpha = 0.82f),
            textAlign = TextAlign.Center,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
    }
}
@Composable
private fun RuntimeDpad(
    control: CustomControl,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var activeSector by remember { mutableStateOf<DpadSector?>(null) }
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)
    Box(
        modifier = modifier
            .pointerInput(control.id, control.dpadAssignments, cancellationKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var currentSector = dpadSector(
                        down.position,
                        size.width,
                        size.height,
                        previous = null
                    )
                    var activePress: Pair<Long, KeyDef>? = null
                    fun pressSector(sector: DpadSector) {
                        control.dpadAssignments[sector]?.let { action ->
                            val token = PhysicalKeyTokens.next()
                            val keyDef = KeyDef(
                                "${control.id}-${sector.name}",
                                action,
                                action = action
                            )
                            activePress = token to keyDef
                            latestOnKeyDown(token, keyDef)
                        }
                    }
                    fun releaseSector() {
                        activePress?.let { (token, keyDef) ->
                            latestOnKeyUp(token, keyDef)
                        }
                        activePress = null
                    }
                    activeSector = currentSector
                    pressSector(currentSector)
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
                            val next = dpadSector(
                                change.position,
                                size.width,
                                size.height,
                                previous = currentSector
                            )
                            if (next != currentSector) {
                                releaseSector()
                                currentSector = next
                                activeSector = next
                                pressSector(next)
                            }
                        }
                    } finally {
                        releaseSector()
                        activeSector = null
                    }
                    if (releasedNormally) {
                        control.dpadAssignments[DpadSector.CENTRE]?.let { action ->
                            val token = PhysicalKeyTokens.next()
                            val keyDef = KeyDef(
                                "${control.id}-release",
                                action,
                                action = action
                            )
                            latestOnKeyDown(token, keyDef)
                            latestOnKeyUp(token, keyDef)
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.46f
            val center = this.center
            val centerRadius = radius * 0.30f
            val isActive = activeSector != null
            drawCircle(PhosphorBlack, radius, center)
            activeSector?.takeIf { it != DpadSector.CENTRE }?.let { sector ->
                drawArc(
                    color = PhosphorPressedFill,
                    startAngle = dpadAngle(sector) - 22.5f,
                    sweepAngle = 45f,
                    useCenter = true,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f)
                )
            }
            if (isActive) {
                drawCircle(
                    PhosphorGreen.copy(alpha = 0.10f),
                    radius,
                    center,
                    style = Stroke(10.dp.toPx())
                )
                drawCircle(
                    PhosphorGreen.copy(alpha = 0.25f),
                    radius,
                    center,
                    style = Stroke(5.dp.toPx())
                )
            }
            repeat(8) { index ->
                val angle = Math.toRadians((index * 45.0) - 90.0)
                drawLine(
                    color = PhosphorDim,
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
                color = if (activeSector == DpadSector.CENTRE) {
                    PhosphorPressedFill
                } else {
                    PhosphorBlack
                },
                radius = centerRadius,
                center = center
            )
            if (activeSector == DpadSector.CENTRE) {
                drawCircle(
                    PhosphorGreen.copy(alpha = 0.18f),
                    centerRadius,
                    center,
                    style = Stroke(8.dp.toPx())
                )
            }
            drawCircle(
                color = if (activeSector == DpadSector.CENTRE) PhosphorGreen else PhosphorDim,
                radius = centerRadius,
                center = center,
                style = Stroke(if (activeSector == DpadSector.CENTRE) 2.dp.toPx() else 1.dp.toPx())
            )
            drawCircle(
                color = if (isActive) PhosphorGreen else PhosphorDim,
                radius = radius,
                center = center,
                style = Stroke(if (isActive) 2.dp.toPx() else 1.dp.toPx())
            )
        }
        Column(Modifier.fillMaxSize()) {
            DpadSector.entries.chunked(3).forEach { row ->
                Row(Modifier.weight(1f)) {
                    row.forEach { sector ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = control.dpadAssignments[sector].orEmpty(),
                                color = if (activeSector == sector) {
                                    Color(0xFFE3FFE5)
                                } else {
                                    PhosphorGreen.copy(alpha = 0.75f)
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeJoystick(
    deadZone: Float,
    sensitivity: Float,
    responseCurve: Float,
    cancellationKey: Int,
    modifier: Modifier
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .pointerInput(deadZone, sensitivity, responseCurve, cancellationKey) {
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
                        val rawX = clamped.x / radius
                        val rawY = clamped.y / radius
                        val magnitude = sqrt(rawX * rawX + rawY * rawY)
                        val scale = if (magnitude <= deadZone) {
                            0f
                        } else {
                            val linear = (magnitude - deadZone) / (1f - deadZone)
                            val curved = linear.toDouble().pow(responseCurve.toDouble()).toFloat()
                            (curved * sensitivity).coerceIn(0f, 1f) / magnitude
                        }
                        EmulatorBridge.nativeSetPaddleAxes(rawX * scale, rawY * scale)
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
                        EmulatorBridge.nativeSetPaddleAxes(0f, 0f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.46f
            val knobRadius = radius * 0.25f
            val center = this.center
            val renderedKnob = Offset(knob.x * 0.70f, knob.y * 0.70f)
            val knobCenter = center + renderedKnob
            drawCircle(PhosphorBlack, radius, center)
            drawCircle(
                PhosphorDim.copy(alpha = 0.55f),
                radius * deadZone.coerceIn(0.05f, 0.95f),
                center,
                style = Stroke(1.dp.toPx())
            )
            if (pressed) {
                val angle = Math.toDegrees(
                    atan2(renderedKnob.y.toDouble(), renderedKnob.x.toDouble())
                ).toFloat()
                drawArc(
                    color = PhosphorGreen,
                    startAngle = angle - 22f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(2.dp.toPx())
                )
                drawCircle(
                    PhosphorGreen.copy(alpha = 0.10f),
                    radius,
                    center,
                    style = Stroke(10.dp.toPx())
                )
            }
            drawCircle(
                if (pressed) PhosphorGreen else PhosphorDim,
                radius,
                center,
                style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
            )
            if (pressed) {
                drawCircle(
                    PhosphorGreen.copy(alpha = 0.18f),
                    knobRadius,
                    knobCenter,
                    style = Stroke(10.dp.toPx())
                )
            }
            drawCircle(
                if (pressed) PhosphorPressedFill else PhosphorBlack,
                knobRadius,
                knobCenter
            )
            drawCircle(
                if (pressed) PhosphorGreen else PhosphorDim,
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
    buttonIndex: Int,
    onPressedChange: (buttonMask: Int, source: String, pressed: Boolean) -> Unit,
    cancellationKey: Int,
    modifier: Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val buttonMask = if (buttonIndex == 2) 0x3 else 1 shl buttonIndex
    Box(
        modifier = modifier
            .pointerInput(buttonIndex, cancellationKey) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(buttonMask, source, true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            event.changes.forEach(PointerInputChange::consume)
                        }
                    } finally {
                        pressed = false
                        onPressedChange(buttonMask, source, false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = if (pressed) 6.dp.toPx() else 3.dp.toPx()
            val topLeft = Offset(inset, inset)
            val faceSize = Size(
                (size.width - inset * 2f).coerceAtLeast(0f),
                (size.height - inset * 2f).coerceAtLeast(0f)
            )
            val corner = CornerRadius(faceSize.minDimension / 2f)
            drawRoundRect(
                if (pressed) PhosphorPressedFill else PhosphorBlack,
                topLeft,
                faceSize,
                corner
            )
            if (pressed) {
                drawRoundRect(
                    PhosphorGreen.copy(alpha = 0.10f),
                    topLeft,
                    faceSize,
                    corner,
                    style = Stroke(12.dp.toPx())
                )
                drawRoundRect(
                    PhosphorGreen.copy(alpha = 0.25f),
                    topLeft,
                    faceSize,
                    corner,
                    style = Stroke(6.dp.toPx())
                )
            }
            drawRoundRect(
                if (pressed) PhosphorGreen else PhosphorDim,
                topLeft,
                faceSize,
                corner,
                style = Stroke(if (pressed) 2.dp.toPx() else 1.dp.toPx())
            )
        }
        Text(
            text = if (buttonIndex == 2) "B0+B1" else "B$buttonIndex",
            color = if (pressed) Color(0xFFE3FFE5) else PhosphorGreen.copy(alpha = 0.82f),
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun dpadSector(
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

private fun sectorGlyph(sector: DpadSector) = when (sector) {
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

private fun keyUsage(profile: CustomInputProfile, action: String): String {
    fun used(side: CustomSide) = profile.controls.any { control ->
        control.side == side && (
            (control.type == CustomControlType.KEY && control.action == action) ||
                (control.type == CustomControlType.DPAD &&
                    action in control.dpadAssignments.values)
            )
    }
    return buildString {
        val left = used(CustomSide.LEFT)
        val right = used(CustomSide.RIGHT)
        when {
            left && right -> append("↔")
            left -> append("←")
            right -> append("→")
        }
    }
}

private fun primitiveUsage(
    profile: CustomInputProfile,
    template: PaletteTemplate
): String {
    val control = profile.controls.firstOrNull {
        when (template) {
            PaletteTemplate.Joystick -> it.type == CustomControlType.JOYSTICK
            PaletteTemplate.B0 ->
                it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 0
            PaletteTemplate.B1 ->
                it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 1
            PaletteTemplate.B01 ->
                it.type == CustomControlType.PADDLE_BUTTON && it.buttonIndex == 2
            else -> false
        }
    } ?: return ""
    return if (control.side == CustomSide.LEFT) "←" else "→"
}

@Composable
private fun ControlFace(label: String, circle: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KeyBackground, if (circle) CircleShape else RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TerminalGreen,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun EditorButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                if (enabled) Color(0xFF193319) else Color(0xFF202020),
                RoundedCornerShape(4.dp)
            )
            .border(
                1.dp,
                if (enabled) TerminalGreen else Color.DarkGray,
                RoundedCornerShape(4.dp)
            )
            .phosphorClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) TerminalGreen else Color.Gray,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily
        )
    }
}

@Composable
private fun JoystickSettingsPanel(
    control: CustomControl,
    onControlChange: (CustomControl) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val sliderColors = SliderDefaults.colors(
        thumbColor = TerminalGreen,
        activeTrackColor = TerminalGreen,
        inactiveTrackColor = Color(0xFF1A3A1A)
    )

    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "JOYSTICK SETTINGS",
                color = TerminalGreen,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "DONE",
                color = TerminalGreen,
                fontFamily = Pocket6502FontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(Color(0xFF0A2A0A), RoundedCornerShape(4.dp))
                    .border(1.dp, TerminalGreen, RoundedCornerShape(4.dp))
                    .clickable { onDone() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            "DEAD ZONE",
            color = Amber,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = control.deadZone,
                onValueChange = { onControlChange(control.copy(deadZone = it)) },
                valueRange = 0f..0.5f,
                colors = sliderColors,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${(control.deadZone * 100).toInt()}%",
                color = Color.White,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp,
                modifier = Modifier.width(36.dp)
            )
        }

        Text(
            "SENSITIVITY",
            color = Amber,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = control.sensitivity,
                onValueChange = { onControlChange(control.copy(sensitivity = it)) },
                valueRange = 0.5f..3.0f,
                colors = sliderColors,
                modifier = Modifier.weight(1f)
            )
            Text(
                "×${"%.1f".format(control.sensitivity)}",
                color = Color.White,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp,
                modifier = Modifier.width(36.dp)
            )
        }

        Text(
            "FEEL",
            color = Amber,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp
        )
        val feelLabel = when {
            control.responseCurve < 0.65f -> "SNAPPY"
            control.responseCurve > 1.5f -> "PRECISE"
            else -> "LINEAR"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = control.responseCurve,
                onValueChange = { onControlChange(control.copy(responseCurve = it)) },
                valueRange = 0.3f..3.0f,
                colors = sliderColors,
                modifier = Modifier.weight(1f)
            )
            Text(
                feelLabel,
                color = Color.White,
                fontFamily = Pocket6502FontFamily,
                fontSize = 9.sp,
                modifier = Modifier.width(52.dp)
            )
        }

        Spacer(Modifier.weight(1f))
    }
}

