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
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
import com.rainbowdev.pocket.core.RARE_CHARACTERS
import com.rainbowdev.pocket.core.RIGHT_DIGITS
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.core.characters
import com.rainbowdev.pocket.core.isCharacter
import com.rainbowdev.pocket.input.KeyCell
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.KeyLook
import com.rainbowdev.pocket.input.KeyTouch
import com.rainbowdev.pocket.input.LayerKey
import com.rainbowdev.pocket.input.PhysicalKeyTokens
import com.rainbowdev.pocket.input.StripFrame
import com.rainbowdev.pocket.input.StripLetters

/** WORDS's commonest punctuation, in the letter layout's spare cells (A–Z: . , by M, ' ? by Z). */
private val WORDS_PUNCTUATION = characters(".,'?")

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
internal fun wordsKeys(layer: StripLayer, left: Boolean, letters: LetterLayout): List<String> = when (layer) {
    StripLayer.LETTERS -> letters.strip(left, WORDS_PUNCTUATION)
    StripLayer.DIGITS -> characters(if (left) LEFT_DIGITS else RIGHT_DIGITS)
    StripLayer.KEYS -> if (left) LEFT_KEYS else RIGHT_KEYS
}

/**
 * INPUT → WORDS, left strip: its letters as [letters] lays them (A–Z: A to M and . ,), one
 * key each, and under them ← and SPACE.
 * On the digits layer: a number pad and $ " :. On the keys layer: & @ % _ ` ~ and CAPS.
 *
 * Tap a letter: it's typed exactly, and the bar under the picture shows the words it starts.
 * Hold ←: deletes, then repeats.
 */
@Composable
fun WordsLeftStrip(words: WordsInput, letters: StripLetters, keys: KeyInputHandler, machineLit: Set<String>, width: Dp, onHaptic: () -> Unit) {
    WordsStrip(left = true, words, letters, keys, machineLit, width, onHaptic) {
        KeyCell("←", KeyTouch.Repeat { onHaptic(); words.delete() })
        KeyCell("SPACE", KeyTouch.Tap { onHaptic(); words.space() })
    }
}

/**
 * INPUT → WORDS, right strip: its letters as [letters] lays them (A–Z: N to Z and ' ?),
 * and under them the layer key ([LayerKey]) and [onReturn]. On the digits layer: sums,
 * brackets, comparisons and the rest; on the keys layer: [ ] \ { } |.
 */
@Composable
fun WordsRightStrip(words: WordsInput, letters: StripLetters, keys: KeyInputHandler, machineLit: Set<String>, width: Dp, onHaptic: () -> Unit, onReturn: () -> Unit) {
    WordsStrip(left = false, words, letters, keys, machineLit, width, onHaptic) {
        LayerKey(words.layer.next, letters, onHaptic, onNextLayer = words::nextLayer)
        KeyCell("RETURN", KeyTouch.Tap { onHaptic(); onReturn() }, look = KeyLook.ACCENT)
    }
}

/**
 * One WORDS strip, dimmed until the machine runs. A character is typed into the line; a
 * key of the machine's (CAPS) is pressed on the Apple's keyboard, as the Full keyboard's
 * is, and lit while it's on, or while the machine lights it ([machineLit], the Atari's
 * CAPS: [com.rainbowdev.pocket.core.KeyboardNow.lit]). A key this machine lacks (CAPS on a II+) is an empty cell.
 */
@Composable
private fun WordsStrip(
    left: Boolean,
    words: WordsInput,
    letters: StripLetters,
    keys: KeyInputHandler,
    machineLit: Set<String>,
    width: Dp,
    onHaptic: () -> Unit,
    bottom: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) = WordsOff(off = !words.running) {
    val shown = wordsKeys(words.layer, left, letters.layout).map { if (keys.isSupported(it)) it else NONE }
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
                lit = action in keys.activeKeyboardActions || action in machineLit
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
