package com.pocket6502.input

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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

@Composable
fun FullKeyboardOverlay(
    keyboardFamily: AppleKeyboardFamily,
    onKeyDown: (Long, KeyDef) -> Unit,
    onKeyUp: (Long, KeyDef) -> Unit,
    cancellationKey: Int,
    onDismiss: () -> Unit,
    ctrlActive: Boolean,
    shiftActive: Boolean,
    capsActive: Boolean,
    opacityIndex: Int,
    onOpacityChange: (Int) -> Unit
) {
    val opacityLevels = listOf(0.5f, 0.7f, 0.9f)
    val opacityLabels = listOf("50%", "70%", "90%")
    val bgAlpha = opacityLevels[opacityIndex]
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
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "◑ ${opacityLabels[opacityIndex]}",
                color = Pocket6502Colors.PhosphorMuted,
                fontSize = 13.sp,
                fontFamily = Pocket6502FontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Pocket6502Colors.Panel)
                    .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
                    .phosphorClickable {
                        onOpacityChange((opacityIndex + 1) % opacityLevels.size)
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
            Text(
                text = "✕",
                color = Pocket6502Colors.PhosphorBright,
                fontSize = 18.sp,
                fontFamily = Pocket6502FontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Pocket6502Colors.Panel)
                    .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(8.dp))
                    .phosphorClickable(onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        Column(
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
    }
}
