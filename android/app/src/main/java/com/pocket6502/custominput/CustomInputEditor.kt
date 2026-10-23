package com.pocket6502.custominput

import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.ui.components.SlideOverlay
import com.pocket6502.input.ViewportKeyboardLayout
import kotlin.math.roundToInt

// The custom-controls editor screen: the strips being edited, with the palette (CustomInputPalette.kt) and a control's settings (CustomInputInspector.kt).

/** A duplicated binding blinks on and off at this pace. */
private const val DUPLICATE_FLASH_MS = 170L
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
            .background(Pocket6502Colors.Background)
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
        // Duplicate-key note: a key dropped where the strip already has it is
        // allowed; a grey note says where the other copy is, and that copy
        // blinks briefly. The note clears itself after a few seconds.
        var duplicateMessage by remember { mutableStateOf("") }
        var duplicateFlash by remember { mutableStateOf<Pair<String, DpadSector?>?>(null) }
        var duplicateToken by remember { mutableStateOf(0) }
        var flashOn by remember { mutableStateOf(false) }
        LaunchedEffect(duplicateToken) {
            if (duplicateToken == 0) return@LaunchedEffect
            repeat(6) {
                flashOn = !flashOn
                delay(DUPLICATE_FLASH_MS)
            }
            flashOn = false
            duplicateFlash = null
            delay(4000 - 6 * 170L)
            duplicateMessage = ""
        }
        var selectedControlId by remember { mutableStateOf<String?>(null) }
        var settingsControlId by remember { mutableStateOf<String?>(null) }
        var labelEditId by remember { mutableStateOf<String?>(null) }
        var layoutSide by remember { mutableStateOf(CustomSide.LEFT) }
        var moveActive by remember { mutableStateOf(false) }
        val moveGroup = remember { mutableStateMapOf<String, Boolean>() }
        var moveAnchorBounds by remember { mutableStateOf<Map<String, LogicalBounds>>(emptyMap()) }
        val currentProfile by rememberUpdatedState(profile)
        val latestOnProfileChange by rememberUpdatedState(onProfileChange)

        // ── Layout: Arrange ──

        fun applyArrange() {
            when (val result = arrangeSide(currentProfile, layoutSide)) {
                is ArrangeResult.Applied -> {
                    val errors = CustomInputValidator.validate(result.profile, profileFamily)
                    if (errors.isEmpty()) {
                        status = ""
                        latestOnProfileChange(result.profile)
                    } else {
                        status = errors.first()
                    }
                }
                is ArrangeResult.Overflow -> {
                    status = result.message
                }
            }
        }

        // ── Layout: Move ──

        fun enterMoveMode() {
            moveActive = true
            selectedControlId = null
            moveGroup.clear()
            currentProfile.controls
                .filter { it.side == layoutSide }
                .forEach { moveGroup[it.id] = true }
        }

        fun exitMoveMode() {
            moveActive = false
            moveGroup.clear()
            moveAnchorBounds = emptyMap()
        }

        fun toggleMoveGroupControl(controlId: String) {
            moveGroup[controlId] = !(moveGroup[controlId] ?: false)
        }

        fun selectAllMoveGroup() {
            currentProfile.controls
                .filter { it.side == layoutSide }
                .forEach { moveGroup[it.id] = true }
        }

        fun clearMoveGroup() {
            moveGroup.keys.toList().forEach { moveGroup[it] = false }
        }

        fun startMoveGroupDrag() {
            moveAnchorBounds = currentProfile.controls
                .filter { moveGroup[it.id] == true }
                .associate { it.id to it.bounds }
        }

        fun applyMoveGroupOffset(totalDx: Float, totalDy: Float) {
            val result = applyMoveOffset(currentProfile, moveAnchorBounds, totalDx, totalDy)
            if (result != null) latestOnProfileChange(result)
        }

        fun onSideChange(newSide: CustomSide) {
            if (moveActive) exitMoveMode()
            layoutSide = newSide
        }

        // Tapping a different control starts a new action, so an old error no longer applies.
        fun selectControl(id: String?) {
            if (id != selectedControlId) status = ""
            selectedControlId = id
        }

        // ── Control CRUD ──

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

        // A key dropped where it's already used on that strip is fine (one key
        // can have several labels, e.g. SPC as FIRE and PAUSE). Say where the
        // other copies are and blink the first one, in case it was a mistake.
        fun existingUses(side: CustomSide, action: String): List<Pair<String, DpadSector?>> =
            currentProfile.controls.filter { it.side == side }.flatMap { control ->
                when (control.type) {
                    CustomControlType.KEY ->
                        if (control.action == action) listOf(control.id to null) else emptyList()
                    CustomControlType.DPAD ->
                        control.dpadAssignments.entries
                            .filter { it.value == action }
                            .map { control.id to it.key }
                    else -> emptyList()
                }
            }

        fun noteDuplicate(template: PaletteTemplate.Key, side: CustomSide) {
            val existing = existingUses(side, template.keyDef.action)
            if (existing.isEmpty()) return
            duplicateMessage =
                "${template.title} IS ALSO ON THIS STRIP (${existing.size + 1} PLACES)"
            duplicateFlash = existing.first()
            duplicateToken++
        }

        fun assignToDpad(template: PaletteTemplate.Key, position: Offset): Boolean {
            val target = currentProfile.controls.firstOrNull { control ->
                control.type == CustomControlType.DPAD &&
                    controlRects[control.id]?.contains(position) == true
            } ?: return false
            val rect = controlRects.getValue(target.id)
            // Same slices as in the game, so the key lands where it will play.
            val sector = dpadSector(
                position - rect.topLeft,
                rect.width.roundToInt(),
                rect.height.roundToInt(),
                previous = null
            )
            // Already on this very segment: nothing to do.
            if (target.dpadAssignments[sector] == template.keyDef.action) return true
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
                noteDuplicate(template, target.side)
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
                // Let go over the palette: the user changed their mind. Cancel quietly.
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
                if (template is PaletteTemplate.Key) noteDuplicate(template, side)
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
                onSelectControl = { selectControl(it) },
                onControlSettings = { settingsControlId = it },
                flash = if (flashOn) duplicateFlash else null,
                moveActive = moveActive && layoutSide == CustomSide.LEFT,
                moveGroupIds = if (layoutSide == CustomSide.LEFT) moveGroup.filterValues { it }.keys else emptySet(),
                onToggleMoveControl = { toggleMoveGroupControl(it) },
                onExitMoveMode = { exitMoveMode() },
                onStartMoveGroupDrag = { startMoveGroupDrag() },
                onMoveGroupOffset = { dx, dy -> applyMoveGroupOffset(dx, dy) },
                onEditLabel = { labelEditId = it },
                centreWidthPx = centerWidthPx,
                locked = settingsControlId != null,
                modifier = Modifier
                    .width(sideWidth)
                    .fillMaxHeight()
            )
            val settingsJoystick = profile.controls.firstOrNull {
                it.id == settingsControlId && it.type == CustomControlType.JOYSTICK
            }
            val settingsDpad = profile.controls.firstOrNull {
                it.id == settingsControlId && it.type == CustomControlType.DPAD
            }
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
                    hint = duplicateMessage.ifBlank {
                        when (
                            profile.controls.firstOrNull { it.id == selectedControlId }?.type
                        ) {
                            CustomControlType.KEY -> "TAP $PENCIL_TOKEN TO RENAME THE KEY"
                            CustomControlType.DPAD -> "TAP A D-PAD KEY TO REMOVE IT · ⚙ CENTRE SETTINGS"
                            else -> ""
                        }
                    },
                    layoutSide = layoutSide,
                    moveActive = moveActive,
                    moveGroupIds = moveGroup.filterValues { it }.keys,
                    onLayoutSideChange = { onSideChange(it) },
                    onArrange = { applyArrange() },
                    onMoveToggle = { if (moveActive) exitMoveMode() else enterMoveMode() },
                    onSelectAll = { selectAllMoveGroup() },
                    onClear = { clearMoveGroup() },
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
                SlideOverlay(target = settingsJoystick) { joystick ->
                    JoystickSettingsPanel(
                        control = joystick,
                        onControlChange = { updateControl(it) },
                        onDone = { settingsControlId = null },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SlideOverlay(target = settingsDpad) { dpad ->
                    DpadSettingsPanel(
                        control = dpad,
                        onControlChange = { updateControl(it) },
                        onDone = { settingsControlId = null },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            CustomEditStrip(
                side = CustomSide.RIGHT,
                profile = profile,
                onControlPositioned = { id, rect -> controlRects[id] = rect },
                onUpdateControl = { updateControl(it) },
                onRemoveControl = { removeControl(it) },
                selectedControlId = selectedControlId,
                onSelectControl = { selectControl(it) },
                onControlSettings = { settingsControlId = it },
                flash = if (flashOn) duplicateFlash else null,
                moveActive = moveActive && layoutSide == CustomSide.RIGHT,
                moveGroupIds = if (layoutSide == CustomSide.RIGHT) moveGroup.filterValues { it }.keys else emptySet(),
                onToggleMoveControl = { toggleMoveGroupControl(it) },
                onExitMoveMode = { exitMoveMode() },
                onStartMoveGroupDrag = { startMoveGroupDrag() },
                onMoveGroupOffset = { dx, dy -> applyMoveGroupOffset(dx, dy) },
                onEditLabel = { labelEditId = it },
                centreWidthPx = centerWidthPx,
                locked = settingsControlId != null,
                modifier = Modifier
                    .width(sideWidth)
                    .fillMaxHeight()
            )
        }

        labelEditId?.let { editId ->
            val control = profile.controls.firstOrNull {
                it.id == editId && it.type == CustomControlType.KEY
            } ?: return@let
            val action = control.action.orEmpty()
            val paletteLabel = KeyActionRegistry.shiftedLabel(action)
                ?: keyboardLayout.keys
                    .map { it.keyDef }
                    .firstOrNull { it.action == action }
                    ?.let { KeyActionRegistry.paletteLabel(it.action, it.text) }
                ?: KeyActionRegistry.displayLabel(action)
            val rect = controlRects[editId]
            val previewSize = with(density) {
                if (rect != null) {
                    rect.width.toDp() to rect.height.toDp()
                } else {
                    48.dp to 40.dp
                }
            }
            KeyLabelDialog(
                action = KeyActionRegistry.displayLabel(action),
                initialText = control.text.ifBlank { paletteLabel },
                defaultLabel = paletteLabel,
                previewWidth = previewSize.first,
                previewHeight = previewSize.second,
                onConfirm = { newText ->
                    updateControl(control.copy(text = newText.ifBlank { paletteLabel }))
                    labelEditId = null
                },
                onDismiss = { labelEditId = null }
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
                    .background(Pocket6502Colors.Amber.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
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
