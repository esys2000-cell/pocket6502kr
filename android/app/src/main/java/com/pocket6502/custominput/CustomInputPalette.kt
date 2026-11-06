package com.pocket6502.custominput

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.input.KeyActionRegistry
import com.pocket6502.input.KeyDef
import com.pocket6502.input.AppleKeyboards
import com.pocket6502.ui.theme.phosphorClickable
import kotlin.math.abs

// The editor's palette: controls and keys to add, and the layout tools.

/** The labels on a touchpad and a mouse button, on the strips and in the editor. */
internal const val TOUCHPAD_LABEL = "TOUCHPAD"
internal const val MOUSE_BUTTON_LABEL = "MOUSE\nBUTTON"

internal sealed interface PaletteTemplate {
    val title: String
    /** The control it places on a strip, as it starts. */
    val settings: ControlSettings
    val type: CustomControlType get() = settings.type

    data class Key(val keyDef: KeyDef) : PaletteTemplate {
        override val title =
            KeyActionRegistry.paletteLabel(keyDef.action, keyDef.text)
        override val settings get() = ControlSettings.Key(keyDef.action, title)
    }

    data object Dpad : PaletteTemplate {
        override val title = "D-PAD"
        override val settings get() = ControlSettings.Dpad()
    }
    data object Joystick : PaletteTemplate {
        override val title = "JOYSTICK"
        override val settings get() = ControlSettings.Joystick()
    }
    /** Fire button 0, 1, or both (2). */
    data class Fire(val index: Int) : PaletteTemplate {
        override val title get() = fireLabel(index)
        override val settings get() = ControlSettings.PaddleButton(index)
    }
    data object Touchpad : PaletteTemplate {
        override val title = TOUCHPAD_LABEL
        override val settings get() = ControlSettings.Touchpad()
    }
    data object MouseButton : PaletteTemplate {
        override val title = MOUSE_BUTTON_LABEL.replace('\n', ' ')
        override val settings get() = ControlSettings.MouseButton
    }

    companion object {
        /** The fire buttons: B0, B1, B0+B1. */
        val FIRE: List<PaletteTemplate> = listOf(Fire(0), Fire(1), Fire(2))

        /** The CONTROLS row on the strips: D-PAD, JOYSTICK, B0, B1, B0+B1. */
        val CONTROLS: List<PaletteTemplate> = listOf(Dpad, Joystick) + FIRE

        /** The MOUSE row on the strips, for a machine with a mouse. */
        val MOUSE: List<PaletteTemplate> = listOf(Touchpad, MouseButton)

        /**
         * The CONTROLS row for a controller: its D-pad and sticks are fixed
         * slots whose mode is set with ⚙, so only the fire buttons are offered.
         */
        val CONTROLLER_CONTROLS: List<PaletteTemplate> = FIRE
    }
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
        val needsBacktick = family.hasLowerCase && regularKeys.none { it.action == "`" }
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
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun CustomPalette(
    profile: CustomInputProfile,
    profileFamily: AppleKeyboardFamily,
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
    modifier: Modifier,
    /** Something has changed since the editor opened (points the SAVE hint at SAVE). */
    changed: Boolean = false,
    /** The CONTROLLER view: no D-PAD tile, USE DEFAULT instead of LAYOUT, tiles can be tapped. */
    controllerView: Boolean,
    onViewChange: (controllerView: Boolean) -> Unit,
    /** A tile tapped (not dragged); only used in the CONTROLLER view. */
    onTileTap: ((PaletteTemplate) -> Unit)?,
    /** A tile's ← → ↔ arrow: which strips it's on, in the view showing. */
    usageOf: (PaletteTemplate) -> String,
    onUseDefault: () -> Unit,
    useDefaultEnabled: Boolean,
    /**
     * Shown above ADD (the CONTROLLER view: the picked D-pad / stick's
     * settings), so the keys stay in view below it.
     */
    topSection: (@Composable () -> Unit)?
) {
    val (regularKeys, specialKeys) = remember(profileFamily) {
        val sortedKeys = AppleKeyboards.keys(profileFamily)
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
                modifier = Modifier.weight(1f).hintTarget(HintTarget.EDITOR_SAVE, enabled = changed && !saving)
            )
        }
        // What's being edited: the on-screen touch strips or the controller's buttons.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
                .hintTarget(HintTarget.EDITOR_VIEW_SWITCH),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PaletteButton(
                label = "TOUCHSCREEN",
                selected = !controllerView,
                onClick = { onViewChange(false) },
                modifier = Modifier.weight(1f)
            )
            PaletteButton(
                label = "CONTROLLER",
                selected = controllerView,
                onClick = { onViewChange(true) },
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
            topSection?.invoke()
            PaletteSectionTitle("ADD")
            PaletteHelpText(
                text = if (controllerView) {
                    "DRAG ONTO A BUTTON, OR PICK ONE AND TAP"
                } else {
                    "DRAG ONTO THE LEFT OR RIGHT STRIP"
                },
                modifier = Modifier.padding(bottom = 2.dp)
            )
            PaletteGroupLabel("CONTROLS")
            val primitives = if (controllerView) PaletteTemplate.CONTROLLER_CONTROLS else PaletteTemplate.CONTROLS
            Row(
                modifier = Modifier.fillMaxWidth().hintTarget(HintTarget.EDITOR_PALETTE_CONTROLS, enabled = !controllerView),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                primitives.forEach { template ->
                    // The strips allow one joystick and each fire button once;
                    // controller buttons may share them.
                    val available = controllerView || placedControl(profile, template) == null
                    PaletteTile(
                        template = template,
                        enabled = available,
                        usage = usageOf(template),
                        onDragStart = onDragStart,
                        onDrag = onDrag,
                        onDrop = onDrop,
                        onDragCancel = onDragCancel,
                        onTap = onTileTap,
                        // The joystick label is longest, so give it more room.
                        modifier = Modifier.weight(
                            if (template == PaletteTemplate.Joystick) 1.6f else 1f
                        )
                    )
                }
            }
            // Touchpads and mouse buttons may be placed any number of times.
            if (!controllerView && profileFamily.hasMouse) {
                PaletteGroupLabel("MOUSE")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaletteTemplate.MOUSE.forEach { template ->
                        PaletteTile(
                            template = template,
                            enabled = true,
                            usage = usageOf(template),
                            onDragStart = onDragStart,
                            onDrag = onDrag,
                            onDrop = onDrop,
                            onDragCancel = onDragCancel,
                            onTap = onTileTap,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            PaletteGroupLabel("KEYS")
            Row(
                modifier = Modifier.fillMaxWidth().hintTarget(HintTarget.EDITOR_KEY_MODES),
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
                usageOf = usageOf,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDrop = onDrop,
                onDragCancel = onDragCancel,
                onTap = onTileTap
            )
            PaletteGroupLabel("SPECIAL KEYS")
            PaletteKeyGrid(
                keys = specialKeys,
                usageOf = usageOf,
                onDragStart = onDragStart,
                onDrag = onDrag,
                onDrop = onDrop,
                onDragCancel = onDragCancel,
                onTap = onTileTap
            )
            if (controllerView) {
                PaletteSectionTitle("DEFAULT")
                PaletteHelpText(
                    text = "GO BACK TO THE BUILT-IN CONTROLLER BUTTONS",
                    modifier = Modifier.padding(bottom = 5.dp)
                )
                PaletteButton(
                    label = "USE DEFAULT",
                    enabled = useDefaultEnabled,
                    onClick = onUseDefault,
                    modifier = Modifier.fillMaxWidth()
                )
            } else LayoutToolsSection(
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
    usageOf: (PaletteTemplate) -> String,
    onDragStart: (PaletteTemplate, Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    onTap: ((PaletteTemplate) -> Unit)?
) {
    keys.chunked(8).forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row.forEach { key ->
                val template = PaletteTemplate.Key(key)
                PaletteTile(
                    template = template,
                    enabled = true,
                    usage = usageOf(template),
                    onDragStart = onDragStart,
                    onDrag = onDrag,
                    onDrop = onDrop,
                    onDragCancel = onDragCancel,
                    onTap = onTap,
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * The one button style in the palette.
 * - Tap button: green outline, green text.
 * - Chosen option ([selected]): filled green, bright text.
 * - [primary] (SAVE): solid green with dark text, so it stands out.
 * - Disabled: grey outline, grey text.
 */
@Composable
internal fun PaletteButton(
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
        primary -> Pocket6502Colors.Phosphor
        selected -> Pocket6502Colors.ActiveFill
        else -> Color.Transparent
    }
    val outline = if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.BorderMuted
    val textColor = when {
        !enabled -> Color.Gray
        primary -> Color.Black
        selected -> Pocket6502Colors.PhosphorBright
        else -> Pocket6502Colors.Phosphor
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
            color = Pocket6502Colors.Phosphor,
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
internal fun PencilBadge(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(Pocket6502Colors.Phosphor, CircleShape),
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
internal const val PENCIL_TOKEN = "✎"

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
            modifier = Modifier.weight(1f).hintTarget(HintTarget.EDITOR_ARRANGE, enabled = sideHasControls && !moveActive)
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
    modifier: Modifier,
    /** Called for a tap (no drag), if set. */
    onTap: ((PaletteTemplate) -> Unit)? = null
) {
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDrop by rememberUpdatedState(onDrop)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val latestOnTap by rememberUpdatedState(onTap)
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
                            } else if (change.changedToUpIgnoreConsumed() && abs(total.y) <= touchSlop) {
                                latestOnTap?.invoke(template)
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
                color = Pocket6502Colors.Amber,
                fontSize = 7.sp,
                fontFamily = Pocket6502FontFamily,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
            )
        }
    }
}
