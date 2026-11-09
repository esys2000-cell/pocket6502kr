package com.rainbowdev.pocket.words

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.LEFT_DIGITS
import com.rainbowdev.pocket.core.LEFT_LETTERS
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.RARE_CHARACTERS
import com.rainbowdev.pocket.core.RIGHT_DIGITS
import com.rainbowdev.pocket.core.RIGHT_LETTERS
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.characters
import com.rainbowdev.pocket.core.isCharacter
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.input.KeyCell
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.KeyLook
import com.rainbowdev.pocket.input.KeyTouch
import com.rainbowdev.pocket.input.PhysicalKeyTokens
import com.rainbowdev.pocket.input.StripFrame

/** WORDS's letters: A–M and N–Z, then the commonest punctuation. */
private val LEFT_WORDS_LETTERS = characters(LEFT_LETTERS + ".,")
private val RIGHT_WORDS_LETTERS = characters(RIGHT_LETTERS + "'?")

/**
 * WORDS's KEYS layer: what a line needs and the other layers lack, the 12 rarer
 * characters and CAPS (IIe). On both strips the characters take the lower rows, near
 * the thumbs; the brackets sit where ( ) ; and < > # are on the digits layer.
 */
private val LEFT_KEYS = List(6) { NONE } + characters(RARE_CHARACTERS.take(6)) + listOf(NONE, NONE, "CAPS")
private val RIGHT_KEYS = List(6) { NONE } + characters(RARE_CHARACTERS.drop(6)) + List(3) { NONE }

/**
 * The keys of one WORDS strip on [layer]: a character is typed into the line; any other
 * key (CAPS) is pressed on the Apple's keyboard.
 */
internal fun wordsKeys(layer: StripLayer, left: Boolean): List<String> = when (layer) {
    StripLayer.LETTERS -> if (left) LEFT_WORDS_LETTERS else RIGHT_WORDS_LETTERS
    StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
    StripLayer.KEYS -> if (left) LEFT_KEYS else RIGHT_KEYS
}

/**
 * INPUT → WORDS, left strip: A to M (and . ,), one key each, and under them ← and SPACE.
 * On the digits layer: a number pad and $ " :. On the keys layer: & @ % _ ` ~ and CAPS.
 *
 * Tap a letter: it's typed exactly, and the bar under the picture shows the words it starts.
 * Hold ←: deletes, then repeats.
 */
@Composable
fun WordsLeftStrip(words: WordsInput, keys: KeyInputHandler, width: Dp, onHaptic: () -> Unit) {
    WordsStrip(left = true, words, keys, width, onHaptic) {
        KeyCell("←", KeyTouch.Repeat { onHaptic(); words.delete() })
        KeyCell("SPACE", KeyTouch.Tap { onHaptic(); words.space() })
    }
}

/**
 * INPUT → WORDS, right strip: N to Z (and ' ?), and under them the layer key and
 * [onReturn]. On the digits layer: sums, brackets, comparisons and the rest; on the keys
 * layer: [ ] \ { } |. The layer key names the layer it goes to.
 */
@Composable
fun WordsRightStrip(words: WordsInput, keys: KeyInputHandler, width: Dp, onHaptic: () -> Unit, onReturn: () -> Unit) {
    WordsStrip(left = false, words, keys, width, onHaptic) {
        KeyCell(
            words.layer.next.label,
            KeyTouch.Tap { onHaptic(); words.nextLayer() },
            modifier = Modifier.hintTarget(HintTarget.LAYER_KEY)
        )
        KeyCell("RETURN", KeyTouch.Tap { onHaptic(); onReturn() }, look = KeyLook.ACCENT)
    }
}

/**
 * One WORDS strip, dimmed until the machine runs. A character is typed into the line; a
 * key of the machine's (CAPS) is pressed on the Apple's keyboard, as the Full keyboard's
 * is, and lit while it's on. A key this machine lacks (CAPS on a II+) is an empty cell.
 */
@Composable
private fun WordsStrip(
    left: Boolean,
    words: WordsInput,
    keys: KeyInputHandler,
    width: Dp,
    onHaptic: () -> Unit,
    bottom: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) = WordsOff(off = !words.running) {
    val shown = wordsKeys(words.layer, left).map { if (keys.isSupported(it)) it else NONE }
    StripFrame(width, shown, key = { action ->
        if (action.isCharacter()) {
            KeyCell(action, KeyTouch.Tap { onHaptic(); words.press(action[0]) }, big = true)
        } else {
            KeyCell(
                KeyActionRegistry.displayLabel(action),
                KeyTouch.Tap {
                    onHaptic()
                    val key = KeyDef(id = action, text = action, action = action)
                    val token = PhysicalKeyTokens.next()
                    keys.pressKey(token, key, haptic = false)
                    keys.releaseKey(token)
                },
                look = KeyLook.MACHINE,
                lamp = true,
                lit = action in keys.activeKeyboardActions
            )
        }
    }, bottom = bottom)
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
