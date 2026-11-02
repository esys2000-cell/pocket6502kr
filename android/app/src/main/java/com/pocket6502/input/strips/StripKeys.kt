package com.pocket6502.input.strips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** How a key reacts to a finger. */
sealed interface KeyTouch {
    /** Acts once, when the finger lifts on it (WORDS: a character into the line). */
    data class Tap(val onTap: () -> Unit) : KeyTouch

    /** Acts on touch, then again and again while held (WORDS's ←, erasing a word in one hold). */
    data class Repeat(val onPress: () -> Unit) : KeyTouch

    /**
     * Down on touch, up on lift (SPLIT: a key of the Apple's, which may be held).
     * [onPress] presses and returns how to let go of that press, so a key held while
     * the layer changes is still let go of, even though its cell now shows another key.
     */
    data class Press(val onPress: () -> (() -> Unit)) : KeyTouch
}

/** What a key looks like. */
enum class KeyLook {
    /** A character: green. */
    CHARACTER,
    /** A key of the machine's (CAPS, ESC, an arrow): outlined amber. */
    MACHINE,
    /** RETURN, the key that acts: filled green, dark text. */
    ACCENT
}

/** Android's own key-repeat timings: the first repeat after this… */
private const val REPEAT_DELAY_MS = 500L
/** …then one every this. */
private const val REPEAT_EVERY_MS = 50L

/**
 * One strip: [keys] in [ROWS] rows of [COLUMNS] (each drawn by [key]; [NONE] an empty
 * cell), then [bottom], the row under them.
 */
@Composable
fun StripFrame(
    width: Dp,
    keys: List<String>,
    key: @Composable RowScope.(action: String) -> Unit,
    bottom: @Composable RowScope.() -> Unit
) {
    Column(
        modifier = Modifier.width(width).fillMaxHeight().background(Color.Black).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            keys.chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { action ->
                        if (action == NONE) Spacer(Modifier.weight(1f)) else key(action)
                    }
                    repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = bottom
        )
    }
}

/**
 * One key. [big]: a character's key (bigger text). [lamp]: a key that stays on (CAPS, a
 * modifier waiting): it has a light, lit while [lit].
 */
@Composable
fun RowScope.KeyCell(
    label: String,
    touch: KeyTouch,
    look: KeyLook = KeyLook.CHARACTER,
    big: Boolean = false,
    lamp: Boolean = false,
    lit: Boolean = false,
    /** Changes when input is cancelled: a touch in progress is dropped. */
    cancellation: Int = 0
) {
    val shape = RoundedCornerShape(8.dp)
    var down by remember { mutableStateOf(false) }
    val edge = when (look) {
        KeyLook.ACCENT -> Pocket6502Colors.Phosphor
        KeyLook.MACHINE -> Pocket6502Colors.Amber.copy(alpha = if (lit) 1f else 0.55f)
        KeyLook.CHARACTER -> Pocket6502Colors.BorderMuted
    }
    val fill = when {
        look == KeyLook.ACCENT -> Pocket6502Colors.Phosphor
        look == KeyLook.MACHINE && lit -> Pocket6502Colors.Amber.copy(alpha = 0.18f)
        down -> Pocket6502Colors.Phosphor.copy(alpha = 0.18f)
        else -> Pocket6502Colors.DarkPanel
    }
    val text = when (look) {
        KeyLook.ACCENT -> Color.Black
        KeyLook.MACHINE -> Pocket6502Colors.Amber
        KeyLook.CHARACTER -> Pocket6502Colors.Phosphor
    }
    // The same cell shows another key on another layer: always act as the current one.
    val current by rememberUpdatedState(touch)
    val scope = rememberCoroutineScope()
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(fill)
            .border(2.dp, edge, shape)
            .pointerInput(touch::class, cancellation) {
                when (touch) {
                    is KeyTouch.Tap -> detectTapGestures(onTap = { (current as? KeyTouch.Tap)?.onTap?.invoke() })
                    is KeyTouch.Repeat -> awaitEachGesture {
                        awaitFirstDown()
                        down = true
                        val press = { (current as? KeyTouch.Repeat)?.onPress?.invoke() }
                        press()
                        val repeating = scope.launch {
                            delay(REPEAT_DELAY_MS)
                            while (isActive) {
                                press()
                                delay(REPEAT_EVERY_MS)
                            }
                        }
                        try { waitForUpOrCancellation() } finally { repeating.cancel(); down = false }
                    }
                    is KeyTouch.Press -> awaitEachGesture {
                        awaitFirstDown()
                        down = true
                        val letGo = (current as? KeyTouch.Press)?.onPress?.invoke()
                        try { waitForUpOrCancellation() } finally { letGo?.invoke(); down = false }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (lamp) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape)
                        .background(if (lit) Pocket6502Colors.Amber else Color.Transparent)
                        .border(1.5.dp, Pocket6502Colors.Amber, CircleShape)
                )
            }
            BasicText(
                text = label,
                maxLines = 1,
                style = TextStyle(color = text, fontFamily = Pocket6502FontFamily, textAlign = TextAlign.Center),
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (big) 26.sp else 15.sp, stepSize = 1.sp),
                modifier = Modifier.padding(4.dp)
            )
        }
    }
}
