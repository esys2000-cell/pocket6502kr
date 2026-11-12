package com.rainbowdev.pocket.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.DeviceControlNames
import com.rainbowdev.pocket.core.DeviceControls
import com.rainbowdev.pocket.core.PortInput
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import kotlin.math.abs

// The editor's palette: controls and keys to add, and the layout tools.

internal sealed interface PaletteTemplate {
    val title: String
    /** The control it places on a strip, as it starts. */
    val settings: ControlSettings
    val type: CustomControlType get() = settings.type

    data class Key(val keyDef: KeyDef) : PaletteTemplate {
        override val title = keyDef.text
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
    /** One of the keyboard's fire buttons ([FireButtons]), by index. */
    data class Fire(val index: Int, override val title: String) : PaletteTemplate {
        override val settings get() = ControlSettings.PaddleButton(index)
    }
    /** A control for one of the machine's devices ([CustomControlType.input]), placed any number of times. */
    data class Device(override val settings: ControlSettings, private val label: String) : PaletteTemplate {
        init {
            require(settings.type.input != null) { "${settings.type} drives no device" }
        }
        override val title get() = DeviceControlNames.inText(label)
    }

    companion object {
        /** The keyboard's fire buttons: the Apple's B0, B1, B0+B1; the C64's FIRE. */
        fun fire(buttons: FireButtons): List<PaletteTemplate> = buttons.indices.map { Fire(it, buttons.label(it)) }

        /** The CONTROLS row on the strips: D-PAD, JOYSTICK, then the fire buttons. */
        fun controls(buttons: FireButtons): List<PaletteTemplate> = listOf(Dpad, Joystick) + fire(buttons)

        /**
         * The device row on the strips: the controls for the inputs [controls]
         * are for. TOUCHPAD and a tile per mouse button (MOUSE BUTTON; LEFT
         * BUTTON, RIGHT BUTTON), DIAL and PADDLE FIRE.
         */
        fun devices(controls: DeviceControls): List<PaletteTemplate> = buildList {
            fun device(settings: ControlSettings) = Device(settings, checkNotNull(settings.type.label))
            if (PortInput.Mouse in controls.inputs) {
                add(device(ControlSettings.Touchpad()))
                controls.mouseButtons.forEachIndexed { index, name -> add(Device(ControlSettings.MouseButton(index), name)) }
            }
            if (PortInput.Dial in controls.inputs) {
                add(device(ControlSettings.Dial))
                add(device(ControlSettings.DialFire))
            }
        }

        /**
         * The CONTROLS row for a controller: its D-pad and sticks are fixed
         * slots whose mode is set with ⚙, so only the fire buttons are offered.
         */
        fun controllerControls(buttons: FireButtons): List<PaletteTemplate> = fire(buttons)
    }
}

/** The KEYS palette selector. Only one mode at a time; resets to NORMAL each time the editor opens. */
enum class PaletteKeyMode(val label: String) {
    NORMAL("NORMAL"),
    SHIFT("⇧ SHIFT"),
    CTRL("CTRL")
}

/**
 * The KEYS tiles for a palette mode.
 * - NORMAL: the keyboard's character keys ([regularKeys], from its
 *   [KeyboardKeys.paletteKeys]).
 * - SHIFT: what SHIFT types on the keyboard's keys ([KeyboardKeys.shiftedKeys],
 *   "⇧1" for !), then the letters (SHIFT+letter is just a capital). A II has
 *   no ` key, so no ~.
 * - CTRL: ^A–^Z, each sending its raw control code in one tap.
 */
fun paletteKeysFor(
    mode: PaletteKeyMode,
    regularKeys: List<KeyDef>,
    family: KeyboardLayout
): List<KeyDef> = when (mode) {
    PaletteKeyMode.NORMAL -> regularKeys
    PaletteKeyMode.SHIFT -> family.keys.shiftedKeys + regularKeys.filter { it.action.length == 1 && it.action[0] in 'A'..'Z' }
    PaletteKeyMode.CTRL -> ('A'..'Z').map { letter ->
        KeyDef(id = "ctrl-$letter", text = "^$letter", action = KeyActionRegistry.ctrlAction(letter))
    }
}
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun CustomPalette(
    profile: CustomInputProfile,
    profileFamily: KeyboardLayout,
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
        val sortedKeys = profileFamily.keys.paletteKeys
            .sortedWith(compareBy<KeyDef> { it.text.uppercase() }.thenBy { it.action })
        sortedKeys.partition {
            profileFamily.actions.metadata(it.action)?.belongsInSpecialPalette == false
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
                    color = PocketTheme.colors.InvalidText,
                    fontSize = 9.sp,
                    fontFamily = PocketTheme.fontFamily,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PocketTheme.colors.InvalidBg, RoundedCornerShape(3.dp))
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
            val primitives = profileFamily.fireButtons.let {
                if (controllerView) PaletteTemplate.controllerControls(it) else PaletteTemplate.controls(it)
            }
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
            // Device controls may be placed any number of times.
            val deviceControls = profileFamily.deviceControls
            if (!controllerView && deviceControls != null) {
                PaletteGroupLabel(deviceControls.title)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaletteTemplate.devices(deviceControls).forEach { template ->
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
        primary -> PocketTheme.colors.Phosphor
        selected -> PocketTheme.colors.ActiveFill
        else -> Color.Transparent
    }
    val outline = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.BorderMuted
    val textColor = when {
        !enabled -> Color.Gray
        primary -> Color.Black
        selected -> PocketTheme.colors.PhosphorBright
        else -> PocketTheme.colors.Phosphor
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
            fontFamily = PocketTheme.fontFamily,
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
            color = PocketTheme.colors.Phosphor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = PocketTheme.fontFamily
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(PocketTheme.colors.PhosphorDim)
        )
    }
}

/** A group label inside a section (CONTROLS, KEYS, SPECIAL KEYS). */
@Composable
private fun PaletteGroupLabel(text: String) {
    Text(
        text = text,
        color = PocketTheme.colors.PhosphorMuted,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = PocketTheme.fontFamily,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    )
}

/** Small help text: one style everywhere in the palette. */
@Composable
private fun PaletteHelpText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = PocketTheme.colors.PhosphorMuted,
        fontSize = 9.sp,
        fontFamily = PocketTheme.fontFamily,
        modifier = modifier
    )
}

/** The rename badge, drawn the same on a selected key and in the palette hint. */
@Composable
internal fun PencilBadge(modifier: Modifier = Modifier, size: Dp = 14.dp) {
    Box(
        modifier = modifier
            .size(size)
            .background(PocketTheme.colors.Phosphor, CircleShape),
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
        color = PocketTheme.colors.Phosphor,
        fontSize = 9.sp,
        fontFamily = PocketTheme.fontFamily,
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
                if (enabled) PocketTheme.colors.PanelRaised else Color.Transparent,
                RoundedCornerShape(5.dp)
            )
            .border(
                1.dp,
                if (enabled) PocketTheme.colors.PhosphorDim else PocketTheme.colors.BorderMuted,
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
            color = if (enabled) PocketTheme.colors.PhosphorBright else Color.Gray,
            textAlign = TextAlign.Center,
            fontSize = 10.sp,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (usage.isNotBlank()) {
            Text(
                text = usage,
                color = PocketTheme.colors.Amber,
                fontSize = 7.sp,
                fontFamily = PocketTheme.fontFamily,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
            )
        }
    }
}
