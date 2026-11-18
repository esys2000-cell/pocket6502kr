package com.rainbowdev.pocket.input

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import com.rainbowdev.pocket.core.KeyFront
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.COLUMNS
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.ROWS
import com.rainbowdev.pocket.design.theme.PocketTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** How a key reacts to a finger. */
sealed interface KeyTouch {
    /** Acts once, when the finger lifts on it (WORDS: a character into the line). */
    data class Tap(val onTap: () -> Unit) : KeyTouch

    /**
     * [onTap] when the finger lifts before the long-press time; still down then, [onHold]
     * instead, and the lift does nothing (the layer key: held, the next letter layout).
     */
    data class TapOrHold(val onTap: () -> Unit, val onHold: () -> Unit) : KeyTouch

    /** Acts on touch, then again and again while held (WORDS's ←, erasing a word in one hold). */
    data class Repeat(val onPress: () -> Unit) : KeyTouch

    /**
     * Down on touch, up on lift (SPLIT: a key of the machine's, which may be held).
     * [onPress] presses and returns the press ([KeyPress]): told when the finger has
     * stayed the long-press time, and let go of on lift, so a key held while the layer
     * changes is still let go of, even though its cell now shows another key.
     */
    data class Press(val onPress: () -> KeyPress) : KeyTouch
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

/** How far a pressed key's face sinks in. */
private val PRESSED_INSET = 2.dp

/** A key stays lit at least this long, so a quick tap shows (under the thumb, then after it). */
private const val MIN_LIT_MS = 100L

/** Whether a key shows pressed: on while touched, and for at least [MIN_LIT_MS]. */
private class PressedLight(private val scope: CoroutineScope) {
    var lit by mutableStateOf(false)
        private set
    private var since = 0L
    private var dimming: Job? = null

    fun on() {
        dimming?.cancel()
        since = SystemClock.uptimeMillis()
        lit = true
    }

    fun off() {
        val left = MIN_LIT_MS - (SystemClock.uptimeMillis() - since)
        dimming = scope.launch {
            if (left > 0) delay(left)
            lit = false
        }
    }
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
 * modifier waiting): it has a light, lit while [lit], a dot; a bar while [locked] (a
 * modifier locked, SHIFT LOCK down), so a lock shows apart from one key's wait. [front]: what's printed on its
 * front ([KeyFrontRow]), under the label, each mark bright while [keyDown] says a key
 * that types it is down.
 */
@Composable
fun RowScope.KeyCell(
    label: String,
    touch: KeyTouch,
    look: KeyLook = KeyLook.CHARACTER,
    big: Boolean = false,
    lamp: Boolean = false,
    lit: Boolean = false,
    locked: Boolean = false,
    front: KeyFront? = null,
    keyDown: (String) -> Boolean = { false },
    /** Changes when input is cancelled: a touch in progress is dropped. */
    cancellation: Int = 0,
    /** For the cell as a whole (e.g. a hint's target). */
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val scope = rememberCoroutineScope()
    val pressed = remember { PressedLight(scope) }
    val down = pressed.lit
    // Pressed, as TOUCHSCREEN's keys: the face sinks in, glows, and its outline and label brighten.
    val edge = when (look) {
        KeyLook.ACCENT -> if (down) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor
        KeyLook.MACHINE -> PocketTheme.colors.Amber.copy(alpha = if (lit || down) 1f else 0.55f)
        KeyLook.CHARACTER -> if (down) PocketTheme.colors.Phosphor else PocketTheme.colors.BorderMuted
    }
    val fill = when {
        look == KeyLook.ACCENT -> if (down) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor
        look == KeyLook.MACHINE && (lit || down) -> PocketTheme.colors.Amber.copy(alpha = if (down) 0.30f else 0.18f)
        down -> PocketTheme.colors.ActiveFill
        else -> PocketTheme.colors.DarkPanel
    }
    val text = when (look) {
        KeyLook.ACCENT -> Color.Black
        KeyLook.MACHINE -> PocketTheme.colors.Amber
        KeyLook.CHARACTER -> if (down) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor
    }
    // The same cell shows another key on another layer: always act as the current one.
    val current by rememberUpdatedState(touch)
    Box(
        modifier = modifier
            .weight(1f)
            .fillMaxHeight()
            // The whole cell takes the touch; only the drawn face sinks in.
            .pointerInput(touch::class, cancellation) {
                when (touch) {
                    is KeyTouch.Tap -> awaitEachGesture {
                        awaitFirstDown()
                        pressed.on()
                        val up = try { waitForUpOrCancellation() } finally { pressed.off() }
                        if (up != null) (current as? KeyTouch.Tap)?.onTap?.invoke()
                    }
                    is KeyTouch.TapOrHold -> awaitEachGesture {
                        awaitFirstDown()
                        pressed.on()
                        try {
                            // true: lifted in time, a tap; false: cancelled; null: still down, a hold.
                            val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() != null }
                            val now = current as? KeyTouch.TapOrHold
                            when (lifted) {
                                true -> now?.onTap?.invoke()
                                false -> Unit
                                null -> {
                                    now?.onHold?.invoke()
                                    waitForUpOrCancellation()
                                }
                            }
                        } finally {
                            pressed.off()
                        }
                    }
                    is KeyTouch.Repeat -> awaitEachGesture {
                        awaitFirstDown()
                        pressed.on()
                        val press = { (current as? KeyTouch.Repeat)?.onPress?.invoke() }
                        press()
                        val repeating = scope.launch {
                            delay(REPEAT_DELAY_MS)
                            while (isActive) {
                                press()
                                delay(REPEAT_EVERY_MS)
                            }
                        }
                        try { waitForUpOrCancellation() } finally { repeating.cancel(); pressed.off() }
                    }
                    is KeyTouch.Press -> awaitEachGesture {
                        awaitFirstDown()
                        pressed.on()
                        val press = (current as? KeyTouch.Press)?.onPress?.invoke()
                        try {
                            val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() ?: Unit }
                            if (lifted == null) {
                                press?.held()
                                waitForUpOrCancellation()
                            }
                        } finally {
                            press?.letGo()
                            pressed.off()
                        }
                    }
                }
            }
            .padding(if (down) PRESSED_INSET else 0.dp)
            .clip(shape)
            .background(fill)
            .drawBehind {
                if (down) {
                    val corner = CornerRadius(8.dp.toPx())
                    drawRoundRect(edge.copy(alpha = 0.10f), cornerRadius = corner, style = Stroke(10.dp.toPx()))
                    drawRoundRect(edge.copy(alpha = 0.25f), cornerRadius = corner, style = Stroke(5.dp.toPx()))
                }
            }
            .border(if (down) 3.dp else 2.dp, edge, shape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (lamp) {
                val light = if (locked) RoundedCornerShape(4.dp) else CircleShape
                Box(
                    Modifier.size(width = if (locked) LOCK_BAR_WIDTH else 8.dp, height = 8.dp).clip(light)
                        .background(if (lit || locked) PocketTheme.colors.Amber else Color.Transparent)
                        .border(1.5.dp, PocketTheme.colors.Amber, light)
                )
            }
            BasicText(
                text = label,
                maxLines = 1,
                style = TextStyle(color = text, fontFamily = PocketTheme.fontFamily, textAlign = TextAlign.Center),
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (big) 26.sp else 15.sp, stepSize = 1.sp),
                modifier = Modifier.padding(4.dp)
            )
            if (front != null) KeyFrontRow(front, keyDown, Modifier.fillMaxWidth().height(FRONT_HEIGHT).padding(horizontal = 4.dp))
        }
    }
}

/** A locked key's light: a bar, three dots wide. */
private val LOCK_BAR_WIDTH = 24.dp

/** A key front's height in a cell: a C64 glyph at 2 × 2 screen pixels a pixel, about. */
private val FRONT_HEIGHT = 14.dp
