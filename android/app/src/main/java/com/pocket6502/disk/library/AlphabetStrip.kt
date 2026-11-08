package com.pocket6502.disk.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily

/**
 * The A–Z jump strip beside the title grid. Tap a letter, or slide a finger
 * along the strip: the grid jumps to the first title of each letter the
 * finger reaches. While the finger is down, a bubble shows the letter.
 * On a short screen every other letter is a dot; sliding still stops on it.
 *
 * The strip is on the right of a landscape screen, so the finger on it is
 * usually the right thumb, and the hand covers what's below and right of
 * it. The bubble goes left of the strip, level with the finger, with a gap
 * wider than a thumb so the thumb never hides it.
 *
 * [letters]: each letter and the grid index of its first title, top to bottom.
 */
@Composable
fun AlphabetStrip(
    letters: List<Pair<Char, Int>>,
    onJump: (gridIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // The letter under the finger (an index into letters), null with no finger down.
    var touched by remember { mutableStateOf<Int?>(null) }
    var fingerY by remember { mutableFloatStateOf(0f) }
    val currentLetters by rememberUpdatedState(letters)
    val currentOnJump by rememberUpdatedState(onJump)

    BoxWithConstraints(modifier = modifier.width(STRIP_WIDTH).fillMaxHeight().padding(bottom = BOTTOM_CLEARANCE)) {
        val density = LocalDensity.current
        // Every letter gets an equal band of the height. When the bands are
        // short, every other letter is drawn as a dot (the first and last are
        // always letters), and a tap on a dot takes the nearest shown letter,
        // so each shown letter is a target two bands tall. Sliding still goes
        // through every letter, and the bubble names it.
        val bandPx = with(density) { maxHeight.toPx() } / letters.size.coerceAtLeast(1)
        val thinned = bandPx < with(density) { MIN_LABEL_BAND.toPx() }
        val labelPx = if (thinned) bandPx * 2 else bandPx
        val fontSize = with(density) { minOf(9.sp.toPx(), labelPx * 0.8f).toSp() }
        val lastIndex = letters.lastIndex
        fun shown(i: Int) = !thinned || i == lastIndex || (i % 2 == 0 && i != lastIndex - 1)
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Restarted when the letters or the dots change, so the rules below are current.
                .pointerInput(letters.size, thinned) {
                    val height = { size.height.toFloat().coerceAtLeast(1f) }
                    fun bandAt(y: Float): Int {
                        val list = currentLetters
                        return (y.coerceIn(0f, height()) / height() * list.size).toInt().coerceIn(0, list.lastIndex)
                    }
                    // A tap on a dot goes to the nearest shown letter: the one above or
                    // below, whichever band edge the finger is closer to.
                    fun tapTarget(y: Float): Int {
                        val band = bandAt(y)
                        if (!thinned || shown(band)) return band
                        val list = currentLetters
                        val bandHeight = height() / list.size
                        val upper = (y - band * bandHeight) < bandHeight / 2
                        return (if (upper) band - 1 else band + 1).coerceIn(0, list.lastIndex)
                            .let { if (shown(it)) it else band }
                    }
                    fun touch(i: Int, y: Float) {
                        val list = currentLetters
                        if (list.isEmpty()) return
                        fingerY = y.coerceIn(0f, height())
                        if (i != touched) {
                            touched = i
                            currentOnJump(list[i].second)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        try {
                            touch(tapTarget(down.position.y), down.position.y)
                            drag(down.id) { change ->
                                change.consume()
                                touch(bandAt(change.position.y), change.position.y)
                            }
                        } finally {
                            // Lifted, or the gesture was taken away: the bubble goes.
                            touched = null
                        }
                    }
                }
        ) {
            letters.forEachIndexed { i, (letter, gridIndex) ->
                val lit = i == touched
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (lit) PocketTheme.colors.ActiveFill else Color.Transparent)
                        // Touch is handled by the strip; TalkBack still gets a button per letter.
                        .semantics {
                            role = Role.Button
                            contentDescription = if (letter == '#') "Jump to titles not starting with a letter" else "Jump to $letter"
                            onClick { onJump(gridIndex); true }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (shown(i) || lit) letter.toString() else "•",
                        color = if (lit) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = fontSize,
                        lineHeight = fontSize,
                        maxLines = 1,
                        softWrap = false,
                        // A letter drawn in a short band may be taller than the band.
                        modifier = Modifier.wrapContentHeight(unbounded = true)
                    )
                }
            }
        }
        touched?.let { i -> letters.getOrNull(i)?.let { (letter, _) -> LetterBubble(letter, fingerY) } }
    }
}

/**
 * The letter under the finger, drawn left of the strip over the grid,
 * centred on the finger's height but kept inside the strip's height (so A
 * and Z don't push it off the screen). Takes no room in the layout.
 */
@Composable
private fun LetterBubble(letter: Char, fingerY: Float) {
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val size = BUBBLE_SIZE.roundToPx()
                val placeable = measurable.measure(Constraints.fixed(size, size))
                val maxTop = (constraints.maxHeight - size).coerceAtLeast(0)
                val top = (fingerY - size / 2f).toInt().coerceIn(0, maxTop)
                val left = -(BUBBLE_GAP.roundToPx() + size)
                layout(0, 0) { placeable.place(left, top) }
            }
            .background(PocketTheme.colors.Panel, CircleShape)
            .border(1.5.dp, PocketTheme.colors.Phosphor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter.toString(),
            color = PocketTheme.colors.Phosphor,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = BUBBLE_LETTER_SIZE,
            lineHeight = BUBBLE_LETTER_SIZE,
            maxLines = 1,
            softWrap = false
        )
    }
}

private val STRIP_WIDTH = 22.dp
/**
 * Kept free under the strip, so Z isn't at the screen's bottom edge, where
 * Android's swipe-up gesture takes touches.
 */
private val BOTTOM_CLEARANCE = 32.dp
/** A letter's band shorter than this, and every other letter becomes a dot. */
private val MIN_LABEL_BAND = 18.dp
/** About a fingertip and a half: readable at arm's length, hides few cards. */
private val BUBBLE_SIZE = 64.dp
private val BUBBLE_LETTER_SIZE = 34.sp
/**
 * From the strip's left edge to the bubble's right edge. A thumb on the strip
 * covers about 30 dp left of its edge; the rest keeps the bubble clear of the
 * thumb's side as it rolls.
 */
private val BUBBLE_GAP = 64.dp
