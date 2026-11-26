package com.rainbowdev.pocket.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.design.components.PocketSlider
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import kotlin.math.roundToInt

@Composable
fun FullKeyboardOverlay(
    keyboardFamily: KeyboardLayout,
    /** What the running machine's keys show on their fronts ([KeyFrontRow]). */
    fronts: KeyFronts,
    /** The keys the machine lights itself ([com.rainbowdev.pocket.core.KeyboardNow.lit]). */
    machineLit: Set<String>,
    /** Presses the keys, as SPLIT's: held, tapped to wait for the next, held to lock. */
    touch: TouchKeys,
    cancellationKey: Int,
    /** 30–100, see [FullKeyboardOpacity]. */
    opacityPercent: Int,
    /** Called live while the slider moves. */
    onOpacityChange: (Int) -> Unit,
    /** Called once when the finger lets go of the slider (save here). */
    onOpacityChangeFinished: () -> Unit,
    /**
     * A toolbar menu is open (the game is paused): everything here (keys,
     * button, slider) steps aside until it closes.
     */
    menuOpen: Boolean = false
) {
    val bgAlpha = FullKeyboardOpacity.coerce(opacityPercent) / 100f
    var pickingOpacity by remember { mutableStateOf(false) }
    // A toolbar menu opening closes the slider, so it's shut when the menu closes.
    LaunchedEffect(menuOpen) { if (menuOpen) pickingOpacity = false }
    // Drawing nothing removes the keys too, so held keys are released.
    if (menuOpen) return
    // Either SHIFT down lights both, as either types the same.
    fun isDown(action: String) = touch.isLit(action, machineLit) ||
        (action in BOTH_SHIFTS && BOTH_SHIFTS.any(touch::isDown))

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // The keys sit at the bottom, below the opacity button's lane, whatever
        // the keyboard's rows: full height, or shorter when there isn't room.
        val rows = keyboardFamily.keys.rows.size
        val keyHeight = ((maxHeight - BUTTON_LANE - KEYBOARD_PADDING) / rows - ROW_GAP * 2).coerceIn(0.dp, KEY_HEIGHT)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = KEYBOARD_PADDING / 2, end = KEYBOARD_PADDING / 2, bottom = KEYBOARD_PADDING / 2, top = BUTTON_LANE),
            verticalArrangement = Arrangement.Bottom
        ) {
            keyboardFamily.keys.rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = ROW_GAP),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    row.forEach { cap ->
                        val keyDef = KeyDef(id = cap.action, text = cap.label, action = cap.action)
                        val isActive = isDown(cap.action)
                        val isLocked = touch.isLocked(cap.action)
                        var isPressed by remember { mutableStateOf(false) }
                        val bg = when {
                            isPressed || isActive ->
                                PocketTheme.colors.ActiveFill.copy(alpha = bgAlpha)
                            else -> PocketTheme.colors.Panel.copy(alpha = bgAlpha)
                        }

                        Box(
                            modifier = Modifier
                                .weight(cap.width)
                                .hintTarget(
                                    HintTarget.KEYBOARD_HINTED_KEY,
                                    enabled = cap.action == keyboardFamily.hintedKey
                                )
                                .hintTarget(HintTarget.WAITING_MODIFIER, enabled = touch.waitsAgain(cap.action))
                                .height(keyHeight)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .border(
                                    if (isPressed || isActive) 2.dp else 1.dp,
                                    // Locked (a modifier, SHIFT LOCK): amber, as SPLIT's locked light.
                                    if (isLocked) {
                                        PocketTheme.colors.Amber.copy(alpha = bgAlpha)
                                    } else if (isPressed || isActive) {
                                        PocketTheme.colors.Phosphor.copy(alpha = bgAlpha)
                                    } else {
                                        PocketTheme.colors.PhosphorDim.copy(alpha = bgAlpha)
                                    },
                                    RoundedCornerShape(6.dp)
                                )
                                .pointerInput(keyDef, cancellationKey) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        isPressed = true
                                        val press = touch.press(keyDef)
                                        try {
                                            // Its finger lifting, or lost; null: still down at the long-press time.
                                            val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                                awaitLift(down.id)
                                            }
                                            if (lifted == null) {
                                                press.held()
                                                awaitLift(down.id)
                                            }
                                        } finally {
                                            isPressed = false
                                            press.letGo()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLocked) {
                                Box(
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                                        .size(width = 16.dp, height = 3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(PocketTheme.colors.Amber.copy(alpha = bgAlpha))
                                )
                            }
                            val shiftGlyph = cap.shifted
                            val front = fronts[cap.action]
                            val labelColor = if (isPressed || isActive) {
                                PocketTheme.colors.PhosphorBright.copy(alpha = bgAlpha)
                            } else {
                                PocketTheme.colors.Phosphor.copy(alpha = bgAlpha)
                            }
                            if (shiftGlyph != null || front != null) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(vertical = 3.dp),
                                    verticalArrangement = Arrangement.SpaceEvenly,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (shiftGlyph != null) {
                                        Text(
                                            text = shiftGlyph,
                                            color = PocketTheme.colors.PhosphorDim.copy(alpha = bgAlpha),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = PocketTheme.fontFamily
                                        )
                                    }
                                    Text(
                                        text = cap.label,
                                        color = labelColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = PocketTheme.fontFamily
                                    )
                                    if (front != null) {
                                        KeyFrontRow(front, ::isDown, Modifier.fillMaxWidth().height(10.dp).padding(horizontal = 2.dp))
                                    }
                                }
                            } else {
                                Text(
                                    text = if (cap.action == "SPC") "␣" else cap.label,
                                    color = labelColor,
                                    fontSize = if (cap.label.length > 2) 11.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = PocketTheme.fontFamily
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (pickingOpacity) {
            // A tap outside the slider closes it and never types a key underneath.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            pickingOpacity = false
                        }
                    }
            )
            OpacitySliderPanel(
                percent = FullKeyboardOpacity.coerce(opacityPercent),
                onPercentChange = onOpacityChange,
                onChangeFinished = onOpacityChangeFinished,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = BUTTON_LANE, end = 12.dp)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CornerButton(
                text = "◑ ${FullKeyboardOpacity.coerce(opacityPercent)}%",
                selected = pickingOpacity,
                onClick = { pickingOpacity = !pickingOpacity },
                modifier = Modifier.hintTarget(HintTarget.FULL_OPACITY)
            )
        }
    }
}

/** A key's height, when the screen has room for every row at it. */
private val KEY_HEIGHT = 48.dp
/** The gap above and below each row. */
private val ROW_GAP = 2.dp
/** Round the keyboard, its bottom and sides (half each side). */
private val KEYBOARD_PADDING = 16.dp
/** The top of the overlay, the opacity button's, which no key goes into: the slider opens below it. */
private val BUTTON_LANE = 62.dp

/** Either SHIFT: either down lights both, as either types the same. */
private val BOTH_SHIFTS = setOf("LSHIFT", "RSHIFT")

/** Waits until the finger [id] lifts, or is lost (cancelled), taking its moves. */
private suspend fun AwaitPointerEventScope.awaitLift(id: PointerId) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return
        change.consume()
        if (!change.pressed) return
    }
}

@Composable
private fun CornerButton(
    text: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val background = if (selected) PocketTheme.colors.DarkPanel else PocketTheme.colors.Panel
    val border = if (selected) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorDim
    Text(
        text = text,
        color = PocketTheme.colors.PhosphorBright,
        fontSize = 13.sp,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

/** KEYBOARD OPACITY slider, 30–100 % in 5 % steps; the keys preview live. */
@Composable
private fun OpacitySliderPanel(
    percent: Int,
    onPercentChange: (Int) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .width(300.dp)
            .clip(shape)
            .background(PocketTheme.colors.PanelRaised)
            .border(1.dp, PocketTheme.colors.PhosphorDim, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "KEYBOARD OPACITY",
                color = PocketTheme.colors.PhosphorMuted,
                fontSize = 11.sp,
                fontFamily = PocketTheme.fontFamily
            )
            Text(
                "$percent%",
                color = PocketTheme.colors.Phosphor,
                fontSize = 14.sp,
                fontFamily = PocketTheme.fontFamily
            )
        }
        PocketSlider(
            value = percent.toFloat(),
            onValueChange = { onPercentChange(FullKeyboardOpacity.coerce(it.roundToInt())) },
            onValueChangeFinished = onChangeFinished,
            valueRange = FullKeyboardOpacity.MIN.toFloat()..FullKeyboardOpacity.MAX.toFloat(),
            steps = FullKeyboardOpacity.SLIDER_STEPS
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${FullKeyboardOpacity.MIN}%", color = PocketTheme.colors.PhosphorMuted, fontSize = 10.sp, fontFamily = PocketTheme.fontFamily)
            Text("${FullKeyboardOpacity.MAX}%", color = PocketTheme.colors.PhosphorMuted, fontSize = 10.sp, fontFamily = PocketTheme.fontFamily)
        }
    }
}
