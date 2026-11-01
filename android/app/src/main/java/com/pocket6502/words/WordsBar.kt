package com.pocket6502.words

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

/** How far the start of a line too long for the bar fades out. */
private val LINE_FADE = 28.dp

/**
 * INPUT → WORDS, on its own row under the picture (hides none of the game): the command
 * so far with the word being spelled underlined, and up to 3 words to tap. When no word
 * fits, the word is spelled a letter at a time (likeliest letter per key, amber) and NEXT
 * changes the last letter to the next likeliest on its key. The wheel button
 * ([WheelIcon]) opens the word wheel ([WordWheel]) with more. Your own words
 * ([UserWords]) have a dashed border: flick one away to forget it.
 * The caller sets the height.
 */
@Composable
fun WordsBar(
    words: WordsInput,
    onHaptic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val line = words.line
    val prediction = words.prediction
    val byLetter = prediction?.byLetter == true
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val shown = if (!words.running) {
            // Nothing can be typed or sent yet: say why.
            buildAnnotatedString {
                withStyle(SpanStyle(color = Pocket6502Colors.Phosphor)) { append("START THE MACHINE TO TYPE") }
            }
        } else buildAnnotatedString {
            withStyle(SpanStyle(color = Pocket6502Colors.PhosphorBright)) {
                line.done.forEach { append(it.uppercase()); append(' ') }
            }
            if (line.typing.isNotEmpty()) {
                // Still loading: a mark per press.
                val word = prediction?.spelled ?: "?".repeat(line.typing.size)
                withStyle(SpanStyle(
                    color = if (byLetter) Pocket6502Colors.Amber else Pocket6502Colors.Phosphor,
                    textDecoration = TextDecoration.Underline
                )) { append(word.uppercase()) }
            }
            withStyle(SpanStyle(color = Pocket6502Colors.Phosphor)) { append("_") }
        }
        LineEnd(shown, Modifier.weight(1f).fillMaxHeight())
        WordsOff(off = !words.running, modifier = Modifier.fillMaxHeight()) {
            Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BarWords(words, byLetter, onHaptic)
            }
        }
    }
}

/** The bar's buttons: NEXT, the wheel button, and the words to tap. */
@Composable
private fun BarWords(words: WordsInput, byLetter: Boolean, onHaptic: () -> Unit) {
    if (byLetter) NextButton(Modifier.hintTarget(HintTarget.WORDS_NEXT)) { onHaptic(); words.next() }
    // More words than the bar shows, and the picture free: the wheel button opens the word wheel.
    if (words.wheelAvailable) {
        val open = words.wheelOpen
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .hintTarget(HintTarget.WORDS_WHEEL_BUTTON)
                .widthIn(min = 40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (open) Pocket6502Colors.ActiveFill else Color.Black)
                .clickable { onHaptic(); words.toggleWheel() },
            contentAlignment = Alignment.Center
        ) { WheelIcon(open) }
    }
    // The first word of yours in the bar: where FLICK TO FORGET points.
    val firstSaved = words.suggestions.firstOrNull(words::isSaved)
    words.suggestions.forEach { word ->
        WordChip(
            label = word.uppercase(),
            saved = words.isSaved(word),
            edge = Pocket6502Colors.Phosphor,
            edgeWidth = 1.dp,
            fontSize = 13.sp,
            padding = PaddingValues(horizontal = 8.dp),
            minWidth = 52.dp,
            onTap = { onHaptic(); words.pick(word) },
            onForget = { onHaptic(); words.forget(word) },
            modifier = Modifier.fillMaxHeight()
                .hintTarget(HintTarget.WORDS_SUGGESTION, enabled = word == words.suggestions.first())
                .hintTarget(HintTarget.WORDS_SAVED_WORD, enabled = word == firstSaved)
        )
    }
}

/**
 * NEXT, while spelling letter by letter: filled amber with dark text, so it reads as a
 * button and not as a word to tap (words are outlined). ↻ comes from Android's font
 * (the Apple font has none), as the Full keyboard's ◑ does.
 */
@Composable
private fun NextButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 52.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Pocket6502Colors.Amber)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "NEXT ↻",
            color = Color.Black,
            fontFamily = Pocket6502FontFamily,
            fontSize = 13.sp,
            maxLines = 1
        )
    }
}

/**
 * One line of [text], from the left like any typing. When it is too long for the
 * space, its end stays in view (that's where you type): the start is cut off and
 * fades out at the left edge.
 */
@Composable
private fun LineEnd(text: AnnotatedString, modifier: Modifier) {
    val style = TextStyle(fontFamily = Pocket6502FontFamily, fontSize = 13.sp)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.clipToBounds()) {
        val overflows = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width >
            constraints.maxWidth
        val pinned = if (overflows) Alignment.End else Alignment.Start
        Text(
            text = text,
            style = style,
            softWrap = false,
            maxLines = 1,
            modifier = Modifier
                .align(if (overflows) Alignment.CenterEnd else Alignment.CenterStart)
                .wrapContentWidth(pinned, unbounded = true)
                .drawWithContent {
                    drawContent()
                    if (overflows) {
                        // The visible left edge: the text's own start is further left, cut off.
                        val left = size.width - constraints.maxWidth
                        drawRect(
                            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), left, left + LINE_FADE.toPx()),
                            topLeft = Offset(left, 0f),
                            size = Size(LINE_FADE.toPx(), size.height)
                        )
                    }
                }
        )
    }
}
