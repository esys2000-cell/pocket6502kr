package com.pocket6502.custominput

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.ui.components.blockTouchesBehind
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyDef
import com.pocket6502.ui.components.SlideOverlay
import com.pocket6502.input.ViewportKeyboardLayout
import com.pocket6502.ui.theme.phosphorClickable
import kotlin.math.abs
import kotlin.math.roundToInt

/** A duplicated binding blinks on and off at this pace. */
private const val DUPLICATE_FLASH_MS = 170L
/** MOVE: the selected group pulses with this half-period. */
private const val MOVE_PULSE_MS = 600
/** MOVE: how fast controls outside the group fade. */
private const val MOVE_DIM_MS = 150
/** A locked switch's warning blinks with this half-period. */
private const val LOCKED_BLINK_MS = 120

private val EditorBackground = Pocket6502Colors.Background
private val StripBackground = Pocket6502Colors.Panel
private val KeyBackground = Pocket6502Colors.PanelRaised
private val PressedBackground = Pocket6502Colors.ActiveFill
private val TerminalGreen = Pocket6502Colors.Phosphor
private val Amber = Pocket6502Colors.Amber
private val InvalidRed = Pocket6502Colors.InvalidRed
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

/** The KEYS palette selector. Only one mode at a time; resets to NORMAL each time the editor opens. */
internal enum class PaletteKeyMode(val label: String) {
    NORMAL("NORMAL"),
    SHIFT("⇧ SHIFT"),
    CTRL("CTRL")
}

/**
 * The KEYS tiles for a palette mode.
 * - NORMAL: the split keyboard's character keys. On the IIe, ` is added as
 *   the last tile: the IIe keyboard has a `/~ key but neither split keyboard
 *   does, so it would otherwise be the one printable character no page
 *   offers. The II and II+ keyboards had no ` key.
 * - SHIFT: the letters (SHIFT+letter is just a capital) plus every shifted
 *   symbol. The symbols are a fixed list, so they're the same on every model,
 *   even where the split keyboard has no key to shift (e.g. ` for ~).
 * - CTRL: ^A–^Z, each sending its raw control code in one tap.
 */
internal fun paletteKeysFor(
    mode: PaletteKeyMode,
    regularKeys: List<KeyDef>,
    family: AppleKeyboardFamily
): List<KeyDef> = when (mode) {
    PaletteKeyMode.NORMAL -> {
        val needsBacktick = family == AppleKeyboardFamily.APPLE_IIE && regularKeys.none { it.action == "`" }
        if (needsBacktick) regularKeys + KeyDef(id = "char-${'`'.code}", text = "`", action = "`")
        else regularKeys
    }
    PaletteKeyMode.SHIFT -> {
        val letters = regularKeys.filter { it.action.length == 1 && it.action[0] in 'A'..'Z' }
        val symbols = KeyActionRegistry.SHIFTED_CHARACTERS.map { c ->
            val action = c.toString()
            KeyDef(
                id = "shift-${c.code}",
                text = KeyActionRegistry.shiftedLabel(action) ?: action,
                action = action
            )
        }
        symbols + letters
    }
    PaletteKeyMode.CTRL -> ('A'..'Z').map { letter ->
        KeyDef(id = "ctrl-$letter", text = "^$letter", action = KeyActionRegistry.ctrlAction(letter))
    }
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
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CustomPalette(
    profile: CustomInputProfile,
    profileFamily: AppleKeyboardFamily,
    keyboardLayout: ViewportKeyboardLayout,
    status: String,
    /** Gray help line under CANCEL/SAVE; an error ([status]) shows instead. */
    hint: String,
    layoutSide: CustomSide,
    moveActive: Boolean,
    moveGroupIds: Set<String>,
    onLayoutSideChange: (CustomSide) -> Unit,
    onArrange: () -> Unit,
    onMoveToggle: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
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
    var keyMode by remember { mutableStateOf(PaletteKeyMode.NORMAL) }
    val modeKeys = remember(regularKeys, keyMode, profileFamily) { paletteKeysFor(keyMode, regularKeys, profileFamily) }
    val sideHasControls = profile.controls.any { it.side == layoutSide }
    val sideControlIds = remember(profile, layoutSide) {
        profile.controls.filter { it.side == layoutSide }.map { it.id }.toSet()
    }
    Column(
        modifier = modifier
            .background(Color.Black)
            .padding(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PaletteButton(
                label = "CANCEL",
                enabled = !saving,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
            PaletteButton(
                label = if (saving) "SAVING" else "SAVE",
                enabled = !saving,
                primary = true,
                onClick = onSave,
                modifier = Modifier.weight(1f)
            )
        }
        // One line for messages: red for errors, muted green for hints.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (status.isNotBlank()) {
                Text(
                    text = status,
                    color = Pocket6502Colors.InvalidText,
                    fontSize = 9.sp,
                    fontFamily = Pocket6502FontFamily,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Pocket6502Colors.InvalidBg, RoundedCornerShape(3.dp))
                        .basicMarquee(iterations = Int.MAX_VALUE)
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                )
            } else if (hint.isNotBlank()) {
                PaletteHintText(
                    hint = hint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE)
                        .padding(horizontal = 4.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            PaletteSectionTitle("ADD")
            PaletteHelpText(
                text = "DRAG ONTO THE LEFT OR RIGHT STRIP",
                modifier = Modifier.padding(bottom = 2.dp)
            )
            PaletteGroupLabel("CONTROLS")
            val primitives = listOf(
                PaletteTemplate.Dpad,
                PaletteTemplate.Joystick,
                PaletteTemplate.B0,
                PaletteTemplate.B1,
                PaletteTemplate.B01
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                primitives.forEach { template ->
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
                        // The joystick label is longest, so give it more room.
                        modifier = Modifier.weight(
                            if (template == PaletteTemplate.Joystick) 1.6f else 1f
                        )
                    )
                }
            }
            PaletteGroupLabel("KEYS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PaletteKeyMode.entries.forEach { mode ->
                    PaletteButton(
                        label = mode.label,
                        selected = keyMode == mode,
                        onClick = { keyMode = mode },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            PaletteKeyGrid(
                keys = modeKeys,
                profile = profile,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDrop = onDrop,
                onDragCancel = onDragCancel
            )
            PaletteGroupLabel("SPECIAL KEYS")
            PaletteKeyGrid(
                keys = specialKeys,
                profile = profile,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDrop = onDrop,
                onDragCancel = onDragCancel
            )
            LayoutToolsSection(
                layoutSide = layoutSide,
                sideHasControls = sideHasControls,
                moveActive = moveActive,
                moveGroupIds = moveGroupIds,
                sideControlIds = sideControlIds,
                onLayoutSideChange = onLayoutSideChange,
                onArrange = onArrange,
                onMoveToggle = onMoveToggle,
                onSelectAll = onSelectAll,
                onClear = onClear
            )
        }
    }
}

@Composable
private fun PaletteKeyGrid(
    keys: List<KeyDef>,
    profile: CustomInputProfile,
    onDragStart: (PaletteTemplate, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
    onDragCancel: () -> Unit
) {
    keys.chunked(8).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row.forEach { key ->
                PaletteTile(
                    template = PaletteTemplate.Key(key),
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

private fun AppleKeyboardFamily.editorLabel(): String = when (this) {
    AppleKeyboardFamily.APPLE_II -> "APPLE II"
    AppleKeyboardFamily.APPLE_IIE -> "APPLE IIe"
}

/**
 * The one button style in the palette.
 * - Tap button: green outline, green text.
 * - Chosen option ([selected]): filled green, bright text.
 * - [primary] (SAVE): solid green with dark text, so it stands out.
 * - Disabled: grey outline, grey text.
 */
@Composable
private fun PaletteButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    primary: Boolean = false
) {
    val shape = RoundedCornerShape(4.dp)
    val fill = when {
        !enabled -> Color.Transparent
        primary -> TerminalGreen
        selected -> Pocket6502Colors.ActiveFill
        else -> Color.Transparent
    }
    val outline = if (enabled) TerminalGreen else Pocket6502Colors.BorderMuted
    val textColor = when {
        !enabled -> Color.Gray
        primary -> Color.Black
        selected -> Pocket6502Colors.PhosphorBright
        else -> TerminalGreen
    }
    Box(
        modifier = modifier
            .height(32.dp)
            .background(fill, shape)
            .border(1.dp, outline, shape)
            .clip(shape)
            .phosphorClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily,
            maxLines = 1
        )
    }
}

/** A palette section title (ADD, LAYOUT) with a divider line after it. */
@Composable
private fun PaletteSectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = TerminalGreen,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Pocket6502Colors.PhosphorDim)
        )
    }
}

/** A group label inside a section (CONTROLS, KEYS, SPECIAL KEYS). */
@Composable
private fun PaletteGroupLabel(text: String) {
    Text(
        text = text,
        color = Pocket6502Colors.PhosphorMuted,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = Pocket6502FontFamily,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    )
}

/** Small help text: one style everywhere in the palette. */
@Composable
private fun PaletteHelpText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Pocket6502Colors.PhosphorMuted,
        fontSize = 9.sp,
        fontFamily = Pocket6502FontFamily,
        modifier = modifier
    )
}

/** The rename badge, drawn the same on a selected key and in the palette hint. */
@Composable
private fun PencilBadge(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(TerminalGreen, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = "Rename key",
            tint = Color.Black,
            modifier = Modifier.size(size * 0.7f)
        )
    }
}

/** Placeholder in hint text that is drawn as [PencilBadge]. */
private const val PENCIL_TOKEN = "✎"

@Composable
private fun PaletteHintText(hint: String, modifier: Modifier = Modifier) {
    val parts = hint.split(PENCIL_TOKEN)
    val text = buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            append(part)
            if (index < parts.lastIndex) appendInlineContent("pencil", PENCIL_TOKEN)
        }
    }
    val inline = mapOf(
        "pencil" to InlineTextContent(
            Placeholder(14.sp, 14.sp, PlaceholderVerticalAlign.Center)
        ) {
            PencilBadge(size = 13.dp)
        }
    )
    Text(
        text = text,
        inlineContent = inline,
        // Bright, not muted: this line carries notes the player must not miss
        // (e.g. "L IS ALSO ON THIS STRIP"). Errors on the same line are red.
        color = Pocket6502Colors.Phosphor,
        fontSize = 9.sp,
        fontFamily = Pocket6502FontFamily,
        maxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun LayoutToolsSection(
    layoutSide: CustomSide,
    sideHasControls: Boolean,
    moveActive: Boolean,
    moveGroupIds: Set<String>,
    sideControlIds: Set<String>,
    onLayoutSideChange: (CustomSide) -> Unit,
    onArrange: () -> Unit,
    onMoveToggle: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit
) {
    PaletteSectionTitle("LAYOUT")
    PaletteHelpText(
        text = "TIDY ONE STRIP AT A TIME",
        modifier = Modifier.padding(bottom = 5.dp)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        PaletteButton(
            label = "← LEFT",
            selected = layoutSide == CustomSide.LEFT,
            onClick = { onLayoutSideChange(CustomSide.LEFT) },
            modifier = Modifier.weight(1f)
        )
        PaletteButton(
            label = "RIGHT →",
            selected = layoutSide == CustomSide.RIGHT,
            onClick = { onLayoutSideChange(CustomSide.RIGHT) },
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(modifier = Modifier.height(5.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        PaletteButton(
            label = "ARRANGE",
            enabled = sideHasControls && !moveActive,
            onClick = onArrange,
            modifier = Modifier.weight(1f)
        )
        PaletteButton(
            label = if (moveActive) "DONE" else "MOVE",
            enabled = sideHasControls,
            selected = moveActive,
            onClick = onMoveToggle,
            modifier = Modifier.weight(1f)
        )
    }
    // Only needed while moving, so only shown then.
    if (moveActive) {
        Spacer(modifier = Modifier.height(5.dp))
        val allSelected = moveGroupIds == sideControlIds && sideControlIds.isNotEmpty()
        val noneSelected = moveGroupIds.isEmpty()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PaletteButton(
                label = "SELECT ALL",
                selected = allSelected,
                onClick = onSelectAll,
                modifier = Modifier.weight(1f)
            )
            PaletteButton(
                label = "SELECT NONE",
                selected = noneSelected,
                onClick = onClear,
                modifier = Modifier.weight(1f)
            )
        }
        PaletteHelpText(
            text = "TAP CONTROLS TO PICK, DRAG TO MOVE",
            modifier = Modifier.padding(top = 4.dp)
        )
    }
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
            .height(40.dp)
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
            .background(
                if (enabled) Pocket6502Colors.PanelRaised else Color.Transparent,
                RoundedCornerShape(5.dp)
            )
            .border(
                1.dp,
                if (enabled) Pocket6502Colors.PhosphorDim else Pocket6502Colors.BorderMuted,
                RoundedCornerShape(5.dp)
            )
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
            color = if (enabled) Pocket6502Colors.PhosphorBright else Color.Gray,
            textAlign = TextAlign.Center,
            fontSize = 10.sp,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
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
            .background(if (moveActive) StripBackground.copy(alpha = 0.85f) else StripBackground)
            .border(
                width = if (moveActive) 2.dp else 1.dp,
                color = if (moveActive) TerminalGreen.copy(alpha = 0.6f) else Pocket6502Colors.ButtonHover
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
                        tint = if (control.hasCustomCentre) TerminalGreen else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(22.dp)
                            .background(Pocket6502Colors.ButtonActive, CircleShape)
                            .border(1.dp, TerminalGreen, CircleShape)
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
                color = TerminalGreen,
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
                    .background(KeyBackground, RoundedCornerShape(5.dp))
            ) {
                KeyLabel(
                    text = control.text.ifBlank {
                        KeyActionRegistry.displayLabel(control.action.orEmpty())
                    },
                    color = TerminalGreen
                )
            }
            if (selected) {
                PencilBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                )
            }
            if (flashing) {
                Box(Modifier.fillMaxSize().background(TerminalGreen.copy(alpha = 0.45f)))
            }
        }
        CustomControlType.JOYSTICK -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
                    .border(2.dp, TerminalGreen, CircleShape),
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
                if (control.buttonIndex == 2) "B0+B1" else "B${control.buttonIndex}",
                circle = true
            )
        CustomControlType.DPAD -> {
            // Tapping an assigned slice clears it. Same slices as in the game.
            // The ⚙ is drawn by the caller, outside this circular clip.
            DpadFace(
                control = control,
                activeSector = null,
                editing = true,
                flashSector = if (flashing) flashSector else null,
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
private fun JoystickSettingsPanel(
    control: CustomControl,
    onControlChange: (CustomControl) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val sliderColors = SliderDefaults.colors(
        thumbColor = TerminalGreen,
        activeTrackColor = TerminalGreen,
        inactiveTrackColor = Pocket6502Colors.EditorBorder
    )

    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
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
                    .background(Pocket6502Colors.DarkPanel, RoundedCornerShape(4.dp))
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
                valueRange = CustomControl.Ranges.DEAD_ZONE,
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
                valueRange = CustomControl.Ranges.SENSITIVITY,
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
                valueRange = CustomControl.Ranges.RESPONSE_CURVE,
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

/**
 * The D-pad's two centre-key settings. They only matter when a key is in
 * the middle; otherwise they're shown dimmed and can't be changed.
 */
@Composable
private fun DpadSettingsPanel(
    control: CustomControl,
    onControlChange: (CustomControl) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val centreKey = control.dpadAssignments[DpadSector.CENTRE]
    Column(
        modifier = modifier
            .background(Color.Black)
            .blockTouchesBehind()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "D-PAD SETTINGS",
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
                    .background(Pocket6502Colors.DarkPanel, RoundedCornerShape(4.dp))
                    .border(1.dp, TerminalGreen, RoundedCornerShape(4.dp))
                    .clickable { onDone() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Tapping a locked switch blinks this, so it's clear why nothing happened.
        var blinkWarning by remember { mutableStateOf(0) }
        val warningAlpha = remember { Animatable(1f) }
        LaunchedEffect(blinkWarning) {
            if (blinkWarning > 0) {
                repeat(3) {
                    warningAlpha.animateTo(0.2f, tween(LOCKED_BLINK_MS))
                    warningAlpha.animateTo(1f, tween(LOCKED_BLINK_MS))
                }
            }
        }
        if (centreKey == null) {
            Text(
                "NO KEY IN THE MIDDLE.\nDRAG A KEY ONTO THE D-PAD'S CENTRE FIRST, THEN COME BACK HERE.",
                color = Amber,
                fontFamily = Pocket6502FontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(warningAlpha.value)
                    .border(2.dp, Amber, RoundedCornerShape(4.dp))
                    .padding(8.dp)
            )
        } else {
            Text(
                "CENTRE KEY: ${KeyActionRegistry.displayLabel(centreKey)}",
                color = Amber,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp
            )
        }
        DpadSettingSwitch(
            title = "PRESS ON LIFT",
            detail = if (control.centreOnLift) {
                "Letting go presses the centre key once. Great for games with a stop key."
            } else {
                "Letting go does not press the centre key."
            },
            checked = control.centreOnLift,
            enabled = centreKey != null,
            onToggle = { onControlChange(control.copy(centreOnLift = it)) },
            onLockedTap = { blinkWarning++ }
        )
        DpadSettingSwitch(
            title = "PRESS WHEN SLIDING IN",
            detail = if (control.centreOnSlide) {
                "Sliding into the middle presses the centre key."
            } else {
                "Sliding into the middle does not press the centre key."
            },
            checked = control.centreOnSlide,
            enabled = centreKey != null,
            onToggle = { onControlChange(control.copy(centreOnSlide = it)) },
            onLockedTap = { blinkWarning++ }
        )
        Text(
            "Tapping the middle always presses the centre key. If both of the " +
                "above settings are OFF, the centre key is only pressed when you tap it.",
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = Pocket6502FontFamily,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun DpadSettingSwitch(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLockedTap: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (enabled) onToggle(!checked) else onLockedTap() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.4f)) {
            Text(
                title,
                color = Color.White,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                detail,
                color = Color.White.copy(alpha = 0.6f),
                fontFamily = Pocket6502FontFamily,
                fontSize = 9.sp
            )
        }
        Text(
            when {
                !enabled -> "LOCKED"
                checked -> "ON"
                else -> "OFF"
            },
            color = if (enabled && checked) Color.Black else if (enabled) TerminalGreen else Color.Gray,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(start = 8.dp)
                .background(
                    if (enabled && checked) TerminalGreen else Pocket6502Colors.DarkPanel,
                    RoundedCornerShape(4.dp)
                )
                .border(1.dp, if (enabled) TerminalGreen else Color.Gray, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

