package com.pocket6502.words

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
import androidx.compose.foundation.layout.width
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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

/**
 * Every layer: one key per character, [COLUMNS] across, 5 rows.
 *
 * Letters: A–M on the left and N–Z on the right, then the commonest punctuation in
 * the 2 cells left over.
 */
internal const val LEFT_LETTERS = "ABCDEFGHIJKLM.,"
internal const val RIGHT_LETTERS = "NOPQRSTUVWXYZ'?"
/**
 * Digits and symbols, for BASIC, DOS and the Monitor. Left: a number pad as on a phone
 * (1–9, then . 0 ,) and BASIC's string and statement marks ($ " :). Right: sums as on
 * a calculator (+ - * / ^ =), then ( ) ; < > # ? ' !. All are on every Apple II's
 * keyboard; the rarer ones (& @ % [ ] \ _) are left to the Full keyboard.
 */
internal const val LEFT_DIGITS = "123456789.0,$\":"
internal const val RIGHT_DIGITS = "+-*/^=();<>#?'!"
private const val COLUMNS = 3

/**
 * INPUT → WORDS, left strip: A to M (and . ,), one key each, and under them ← and SPACE.
 * On the digits layer: a number pad and $ " :.
 *
 * Tap a letter: it's typed exactly, and the bar under the picture shows the words it starts.
 * Hold ←: deletes, then repeats.
 */
@Composable
fun WordsLeftStrip(words: WordsInput, width: Dp, onHaptic: () -> Unit) {
    WordsStripFrame(LEFT_LETTERS, LEFT_DIGITS, words, width, onHaptic) {
        RepeatKey("←", onPress = { onHaptic(); words.delete() })
        WordKeyCell("SPACE", onTap = { onHaptic(); words.space() })
    }
}

/**
 * INPUT → WORDS, right strip: N to Z (and ' ?), and under them the layer key and
 * [onReturn]. On the digits layer: sums, brackets, comparisons and the rest. The layer
 * key names the layer it goes to: 123 (digits and symbols), or ABC (letters again).
 */
@Composable
fun WordsRightStrip(words: WordsInput, width: Dp, onHaptic: () -> Unit, onReturn: () -> Unit) {
    WordsStripFrame(RIGHT_LETTERS, RIGHT_DIGITS, words, width, onHaptic) {
        WordKeyCell(
            when (words.layer.next) {
                WordsInput.Layer.LETTERS -> "ABC"
                WordsInput.Layer.DIGITS -> "123"
            },
            onTap = { onHaptic(); words.nextLayer() }
        )
        WordKeyCell("RETURN", accent = true, onTap = { onHaptic(); onReturn() })
    }
}

/** One strip: its keys (letters, or digits and symbols), then [bottom]. Dimmed until the machine runs. */
@Composable
private fun WordsStripFrame(
    letters: String,
    digits: String,
    words: WordsInput,
    width: Dp,
    onHaptic: () -> Unit,
    bottom: @Composable RowScope.() -> Unit
) = WordsOff(off = !words.running) {
    Column(
        modifier = Modifier.width(width).fillMaxHeight().background(Color.Black).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            KeyArea(if (words.layer == WordsInput.Layer.LETTERS) letters else digits, words, onHaptic)
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = bottom
        )
    }
}

/** How much of WORDS shows while it's off. */
private const val OFF_ALPHA = 0.35f

/**
 * WORDS while it can't type ([off]: the machine isn't running): [content] dimmed, and
 * every touch on it taken, so no key reacts or buzzes.
 */
@Composable
internal fun WordsOff(off: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.alpha(if (off) OFF_ALPHA else 1f)) { content() }
        if (off) {
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
                }
            )
        }
    }
}

/** Android's own key-repeat timings: the first repeat after this… */
private const val REPEAT_DELAY_MS = 500L
/** …then one every this. */
private const val REPEAT_EVERY_MS = 50L

/** A key that acts on press, and again and again while held (← erases a word in one hold). */
@Composable
private fun RowScope.RepeatKey(label: String, onPress: () -> Unit) {
    val press by rememberUpdatedState(onPress)
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(if (held) Pocket6502Colors.Phosphor.copy(alpha = 0.18f) else Pocket6502Colors.DarkPanel)
            .border(2.dp, Pocket6502Colors.BorderMuted, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    held = true
                    press()
                    val repeating = scope.launch {
                        delay(REPEAT_DELAY_MS)
                        while (isActive) {
                            press()
                            delay(REPEAT_EVERY_MS)
                        }
                    }
                    waitForUpOrCancellation()
                    repeating.cancel()
                    held = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            style = TextStyle(color = Pocket6502Colors.Phosphor, fontFamily = Pocket6502FontFamily, textAlign = TextAlign.Center),
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 15.sp, stepSize = 1.sp),
            modifier = Modifier.padding(4.dp)
        )
    }
}

/** The key area: [keys] in rows of [COLUMNS], every key typing exactly its character. */
@Composable
private fun KeyArea(keys: String, words: WordsInput, onHaptic: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.chunked(COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { c ->
                    WordKeyCell(c.toString(), big = true, onTap = { onHaptic(); words.pressExact(c) })
                }
                repeat(COLUMNS - row.length) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One key. [lit]: a held key's letter (outlined bright, faint fill). [accent]: RETURN, the
 * key that acts, filled green with dark text, so it never looks lit, as NEXT is filled amber.
 */
@Composable
private fun RowScope.WordKeyCell(
    label: String,
    big: Boolean = false,
    lit: Boolean = false,
    accent: Boolean = false,
    onTap: () -> Unit,
    onHold: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(8.dp)
    val edge = if (accent || lit) Pocket6502Colors.Phosphor else Pocket6502Colors.BorderMuted
    val fill = when {
        accent -> Pocket6502Colors.Phosphor
        lit -> Pocket6502Colors.Phosphor.copy(alpha = 0.18f)
        else -> Pocket6502Colors.DarkPanel
    }
    // The same cell is reused across layers (letters, digits): always call the current action.
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .background(fill)
            .border(2.dp, edge, shape)
            .pointerInput(onHold != null) {
                detectTapGestures(
                    onTap = { tap() },
                    onLongPress = if (onHold != null) { _ -> hold?.invoke() } else null
                )
            },
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = label,
            maxLines = 1,
            style = TextStyle(
                color = when {
                    accent -> Color.Black
                    lit -> Pocket6502Colors.PhosphorBright
                    else -> Pocket6502Colors.Phosphor
                },
                fontFamily = Pocket6502FontFamily,
                textAlign = TextAlign.Center
            ),
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (big) 26.sp else 15.sp, stepSize = 1.sp),
            modifier = Modifier.padding(4.dp)
        )
    }
}
