package com.pocket6502.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import kotlin.math.roundToInt

@Composable
fun FullKeyboardOverlay(
    keyboardFamily: AppleKeyboardFamily,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    cancellationKey: Int,
    ctrlActive: Boolean,
    shiftActive: Boolean,
    capsActive: Boolean,
    /** 30–100, see [FullKeyboardOpacity]. */
    opacityPercent: Int,
    /** Called live while the slider moves. */
    onOpacityChange: (Int) -> Unit,
    /** Called once when the finger lets go of the slider (save here). */
    onOpacityChangeFinished: () -> Unit,
    /** HIDE: the key rows are gone, so nothing can be typed; only the buttons stay. */
    hidden: Boolean,
    onHiddenChange: (Boolean) -> Unit,
    /**
     * A toolbar menu is open (the game is paused): everything here (keys,
     * buttons, slider) steps aside until it closes, without changing [hidden].
     */
    menuOpen: Boolean = false
) {
    val bgAlpha = FullKeyboardOpacity.coerce(opacityPercent) / 100f
    var pickingOpacity by remember { mutableStateOf(false) }
    // A toolbar menu opening closes the slider, so it's shut when the menu closes.
    LaunchedEffect(menuOpen) { if (menuOpen) pickingOpacity = false }
    // Drawing nothing removes the keys too, so held keys are released.
    if (menuOpen) return
    val latestOnKeyDown by rememberUpdatedState(onKeyDown)
    val latestOnKeyUp by rememberUpdatedState(onKeyUp)

    val keyboardRows = if (keyboardFamily == AppleKeyboardFamily.APPLE_II) {
        listOf(
            listOf("ESC", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=", "REPT"),
            listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "[", "]", "\\"),
            listOf("CTL", "A", "S", "D", "F", "G", "H", "J", "K", "L", ";", "'", "RET"),
            listOf("SHF", "Z", "X", "C", "V", "B", "N", "M", ",", ".", "/", "SHF"),
            listOf("SPACE", "←", "→")
        )
    } else {
        listOf(
            listOf("ESC", "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "-", "=", "DEL"),
            listOf("TAB", "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "[", "]", "\\"),
            listOf("CTL", "A", "S", "D", "F", "G", "H", "J", "K", "L", ";", "'", "RET"),
            listOf("SHF", "Z", "X", "C", "V", "B", "N", "M", ",", ".", "/", "SHF"),
            listOf("CAP", "`", "OA", "SPACE", "SA", "←", "→", "↓", "↑")
        )
    }

    fun labelToKeyDef(label: String): KeyDef {
        val action = when (label) {
            "ESC" -> "ESC"
            "TAB" -> "TAB"
            "CTL" -> "CTRL"
            "SHF" -> "LSHIFT"
            "CAP" -> "CAPS"
            "OA" -> "OPEN_APPLE"
            "SA" -> "SOLID_APPLE"
            "RET" -> "RET"
            "DEL" -> "DEL"
            "SPACE" -> "SPC"
            else -> label
        }
        return KeyDef(id = label, text = label, action = action)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // HIDE takes the rows out entirely (not just transparent), so taps
        // reach nothing and held keys are released as their gestures end.
        if (!hidden) Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            keyboardRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    row.forEach { label ->
                        val keyDef = labelToKeyDef(label)
                        val isActive = when (keyDef.action) {
                            "CTRL" -> ctrlActive
                            "LSHIFT" -> shiftActive
                            "CAPS" -> capsActive
                            else -> false
                        }
                        val weight = when (label) {
                            "SPACE" -> 4f
                            "RET", "DEL", "TAB" -> 1.5f
                            "SHF", "CTL" -> 1.3f
                            else -> 1f
                        }
                        var isPressed by remember { mutableStateOf(false) }
                        val bg = when {
                            isPressed || isActive ->
                                Pocket6502Colors.ActiveFill.copy(alpha = bgAlpha)
                            else -> Pocket6502Colors.Panel.copy(alpha = bgAlpha)
                        }

                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .height(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bg)
                                .border(
                                    if (isPressed || isActive) 2.dp else 1.dp,
                                    if (isPressed || isActive) {
                                        Pocket6502Colors.Phosphor.copy(alpha = bgAlpha)
                                    } else {
                                        Pocket6502Colors.PhosphorDim.copy(alpha = bgAlpha)
                                    },
                                    RoundedCornerShape(6.dp)
                                )
                                .pointerInput(keyDef, cancellationKey) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val token = PhysicalKeyTokens.next()
                                        isPressed = true
                                        latestOnKeyDown(token, keyDef)
                                        try {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes
                                                    .firstOrNull { it.id == down.id }
                                                    ?: break
                                                change.consume()
                                                if (!change.pressed) break
                                            }
                                        } finally {
                                            isPressed = false
                                            latestOnKeyUp(token, keyDef)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val shiftGlyph = ShiftLegends.shiftOf(label)
                            val labelColor = if (isPressed || isActive) {
                                Pocket6502Colors.PhosphorBright.copy(alpha = bgAlpha)
                            } else {
                                Pocket6502Colors.Phosphor.copy(alpha = bgAlpha)
                            }
                            if (shiftGlyph != null) {
                                Box(modifier = Modifier.fillMaxSize().padding(vertical = 4.dp)) {
                                    Text(
                                        text = shiftGlyph,
                                        color = Pocket6502Colors.PhosphorDim.copy(alpha = bgAlpha),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = Pocket6502FontFamily,
                                        modifier = Modifier.align(Alignment.TopCenter)
                                    )
                                    Text(
                                        text = label,
                                        color = labelColor,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = Pocket6502FontFamily,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 2.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = if (label == "SPACE") "␣" else label,
                                    color = labelColor,
                                    fontSize = if (label.length > 2) 11.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = Pocket6502FontFamily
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
                    .padding(top = 62.dp, end = 12.dp)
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
                onClick = { pickingOpacity = !pickingOpacity }
            )
            CornerButton(
                text = if (hidden) "SHOW" else "HIDE",
                amber = hidden,
                onClick = {
                    pickingOpacity = false
                    onHiddenChange(!hidden)
                }
            )
        }
    }
}

@Composable
private fun CornerButton(
    text: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    amber: Boolean = false
) {
    val shape = RoundedCornerShape(8.dp)
    val background = when {
        amber -> Pocket6502Colors.Amber
        selected -> Pocket6502Colors.DarkPanel
        else -> Pocket6502Colors.Panel
    }
    val border = when {
        amber -> Pocket6502Colors.Amber
        selected -> Pocket6502Colors.Phosphor
        else -> Pocket6502Colors.PhosphorDim
    }
    Text(
        text = text,
        color = if (amber) Pocket6502Colors.Background else Pocket6502Colors.PhosphorBright,
        fontSize = 13.sp,
        fontFamily = Pocket6502FontFamily,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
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
            .background(Pocket6502Colors.PanelRaised)
            .border(1.dp, Pocket6502Colors.PhosphorDim, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "KEYBOARD OPACITY",
                color = Pocket6502Colors.PhosphorMuted,
                fontSize = 11.sp,
                fontFamily = Pocket6502FontFamily
            )
            Text(
                "$percent%",
                color = Pocket6502Colors.Phosphor,
                fontSize = 14.sp,
                fontFamily = Pocket6502FontFamily
            )
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onPercentChange(FullKeyboardOpacity.coerce(it.roundToInt())) },
            onValueChangeFinished = onChangeFinished,
            valueRange = FullKeyboardOpacity.MIN.toFloat()..FullKeyboardOpacity.MAX.toFloat(),
            steps = FullKeyboardOpacity.SLIDER_STEPS,
            colors = SliderDefaults.colors(
                thumbColor = Pocket6502Colors.PhosphorBright,
                activeTrackColor = Pocket6502Colors.Phosphor,
                inactiveTrackColor = Pocket6502Colors.Divider
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${FullKeyboardOpacity.MIN}%", color = Pocket6502Colors.PhosphorMuted, fontSize = 10.sp, fontFamily = Pocket6502FontFamily)
            Text("${FullKeyboardOpacity.MAX}%", color = Pocket6502Colors.PhosphorMuted, fontSize = 10.sp, fontFamily = Pocket6502FontFamily)
        }
    }
}
