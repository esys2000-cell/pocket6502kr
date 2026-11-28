package com.rainbowdev.pocket.words

import androidx.compose.foundation.Canvas
import com.rainbowdev.pocket.design.components.MenuPopup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.components.CommandMenuItem
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme

/** How far the start of a line too long for the bar fades out. */
private val LINE_FADE = 28.dp

/** The widest a word in the bar gets, so the line always keeps its room: a longer one fades out. */
private val BAR_WORD_MAX_WIDTH = 120.dp

/**
 * INPUT → WORDS, on its own row under the picture (hides none of the game): the command
 * so far with the word being typed underlined, in the case it will be sent ([capitals]:
 * the Apple gets capitals, see [com.rainbowdev.pocket.input.KeyInputHandler.typesCapitals]),
 * and up to 3 words to tap. The wheel button
 * ([WheelIcon]) opens the word wheel ([WordWheel]) with more. Your own words
 * ([UserWords]) have a dashed border: flick one away to forget it. The book at the
 * left ([BookIcon], dim with no list on) lists every word list to switch ([onToggleList]).
 * While the machine is off the bar only says so, beside the book: there are no words to tap.
 * The caller sets the height.
 */
@Composable
fun WordsBar(
    words: WordsInput,
    capitals: Boolean,
    onHaptic: () -> Unit,
    wordLists: List<BuiltInWordList>,
    onToggleList: (BuiltInWordList) -> Unit,
    modifier: Modifier = Modifier
) {
    val line = words.line
    fun sent(text: String) = if (capitals) text.uppercase() else text
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ListsButton(wordLists, words.lists, onHaptic, onToggleList)
        val shown = if (!words.running) {
            // Nothing can be typed or sent yet: say why.
            buildAnnotatedString {
                withStyle(SpanStyle(color = PocketTheme.colors.Phosphor)) { append("START THE MACHINE TO TYPE") }
            }
        } else buildAnnotatedString {
            withStyle(SpanStyle(color = PocketTheme.colors.PhosphorBright)) {
                line.done.forEach { append(sent(it)); append(' ') }
            }
            if (line.typing.isNotEmpty()) {
                withStyle(SpanStyle(
                    color = PocketTheme.colors.Phosphor,
                    textDecoration = TextDecoration.Underline
                )) { append(sent(line.typing)) }
            }
            withStyle(SpanStyle(color = PocketTheme.colors.Phosphor)) { append("_") }
        }
        LineEnd(shown, Modifier.weight(1f).fillMaxHeight())
        // Words that can't be sent yet would only squeeze the message.
        if (words.running) BarWords(words, onHaptic)
    }
}

/** The book: a tap opens a row for each word list, ON or OFF; a tap on one switches it and the menu stays open. */
@Composable
private fun ListsButton(
    wordLists: List<BuiltInWordList>,
    lists: WordListChoice,
    onHaptic: () -> Unit,
    onToggleList: (BuiltInWordList) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxHeight()) {
        BarIconButton(
            open,
            name = "Word lists",
            action = "Open the word lists",
            onClick = { onHaptic(); open = true },
            modifier = Modifier.hintTarget(HintTarget.WORDS_LISTS_BUTTON)
        ) { BookIcon(lit = lists.on.isNotEmpty()) }
        MenuPopup(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier
                .background(PocketTheme.colors.Panel)
                .border(1.dp, PocketTheme.colors.Divider)
        ) {
            wordLists.forEach { list ->
                CommandMenuItem(label = list.label, value = if (list in lists) "ON" else "OFF") {
                    onHaptic()
                    onToggleList(list)
                }
            }
        }
    }
}

/**
 * An open book, the word lists: two pages meeting at the spine, two lines of text on each.
 * Dim when no list is on. Drawn on a 22-unit grid, the size of [WheelIcon].
 */
@Composable
private fun BookIcon(lit: Boolean) {
    val color = if (lit) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted
    Canvas(Modifier.size(22.dp)) {
        val u = size.minDimension / 22f
        // One page, from the spine (x 11) to its outer edge: its top and bottom curve like a page.
        fun page(edge: Float) = Path().apply {
            fun x(along: Float) = (11 + (edge - 11) * along) * u
            moveTo(x(0f), 5.5f * u)
            cubicTo(x(0.3f), 4 * u, x(0.65f), 3.8f * u, x(1f), 4.5f * u)
            lineTo(x(1f), 17.5f * u)
            cubicTo(x(0.65f), 16.8f * u, x(0.3f), 17 * u, x(0f), 18.5f * u)
            close()
        }
        val outline = Stroke(width = 1.6f * u, join = StrokeJoin.Round)
        drawPath(page(2.5f), color, style = outline)
        drawPath(page(19.5f), color, style = outline)
        for (y in listOf(8f, 11f)) for (x in listOf(5f, 13.5f)) {
            drawLine(color.copy(alpha = 0.75f), Offset(x * u, y * u), Offset((x + 3.5f) * u, y * u), 1.1f * u, StrokeCap.Round)
        }
    }
}

/** A bar button drawn as an icon (the book, the wheel button): lit while what it opens is open. */
@Composable
private fun BarIconButton(
    open: Boolean,
    name: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 40.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (open) PocketTheme.colors.ActiveFill else Color.Black)
            .clickable(onClickLabel = action, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) { icon() }
}

/** The bar's buttons: the wheel button and the words to tap. */
@Composable
private fun BarWords(words: WordsInput, onHaptic: () -> Unit) {
    // More words than the bar shows, and the picture free: the wheel button opens the word wheel.
    if (words.wheelAvailable) {
        val open = words.wheelOpen
        BarIconButton(
            open,
            name = "Word wheel",
            action = if (open) "Close the word wheel" else "Open the word wheel",
            onClick = { onHaptic(); words.toggleWheel() },
            modifier = Modifier.hintTarget(HintTarget.WORDS_WHEEL_BUTTON)
        ) { WheelIcon(open) }
    }
    // The first word of yours in the bar: where FLICK TO FORGET points.
    val firstSaved = words.suggestions.firstOrNull(words::isSaved)
    words.suggestions.forEach { word ->
        WordChip(
            label = word.uppercase(),
            saved = words.isSaved(word),
            edge = PocketTheme.colors.Phosphor,
            edgeWidth = 1.dp,
            fontSize = 13.sp,
            padding = PaddingValues(horizontal = 8.dp),
            minWidth = 52.dp,
            onTap = { onHaptic(); words.pick(word) },
            onForget = { onHaptic(); words.forget(word) },
            modifier = Modifier.fillMaxHeight()
                .hintTarget(HintTarget.WORDS_SUGGESTION, enabled = word == words.suggestions.first())
                .hintTarget(HintTarget.WORDS_SAVED_WORD, enabled = word == firstSaved),
            maxWidth = BAR_WORD_MAX_WIDTH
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
    val style = TextStyle(fontFamily = PocketTheme.fontFamily, fontSize = 13.sp)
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
