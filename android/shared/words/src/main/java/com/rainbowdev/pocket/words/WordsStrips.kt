package com.rainbowdev.pocket.words

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardKeys
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.NONE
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
 * The keys of one WORDS strip on [layer]: SPLIT's ([KeyboardKeys.split]), but WORDS's
 * punctuation in the letters' spare cells, where SPLIT has CTRL and ⇧ (which don't go
 * with a line typed as text; ESC and CAPS are on KEYS too). A character is typed into
 * the line; any other key (ESC, the arrows) is pressed on the machine at once.
 */
internal fun wordsKeys(layer: StripLayer, left: Boolean, letters: LetterLayout, machine: KeyboardKeys): List<String> =
    if (layer == StripLayer.LETTERS) letters.strip(left, WORDS_PUNCTUATION) else machine.split(layer, left, letters)

/**
 * INPUT → WORDS, left strip: its letters as [letters] lays them (A–Z: A to M and . ,), one
 * key each, and under them ← and SPACE. The digits and keys layers are SPLIT's ([wordsKeys]).
 *
 * Tap a letter: it's typed exactly, and the bar under the picture shows the words it starts.
 * Hold ←: deletes, then repeats.
 */
@Composable
fun WordsLeftStrip(words: WordsInput, letters: StripLetters, family: KeyboardLayout, keys: KeyInputHandler, machineLit: Set<String>, width: Dp, onHaptic: () -> Unit) {
    WordsStrip(left = true, words, letters, family, keys, machineLit, width, onHaptic) {
        KeyCell("←", KeyTouch.Repeat { onHaptic(); words.delete() })
        KeyCell("SPACE", KeyTouch.Tap { onHaptic(); words.space() })
    }
}

/**
 * INPUT → WORDS, right strip: its letters as [letters] lays them (A–Z: N to Z and ' ?),
 * and under them the layer key ([LayerKey]) and [onReturn]. The digits and keys layers
 * are SPLIT's ([wordsKeys]).
 */
@Composable
fun WordsRightStrip(words: WordsInput, letters: StripLetters, family: KeyboardLayout, keys: KeyInputHandler, machineLit: Set<String>, width: Dp, onHaptic: () -> Unit, onReturn: () -> Unit) {
    WordsStrip(left = false, words, letters, family, keys, machineLit, width, onHaptic) {
        LayerKey(words.layer.next, letters, onHaptic, onNextLayer = words::nextLayer)
        KeyCell("RETURN", KeyTouch.Tap { onHaptic(); onReturn() }, look = KeyLook.ACCENT)
    }
}

/**
 * One WORDS strip of [family]'s keys, dimmed until the machine runs. A character is typed
 * into the line; a key of the machine's (ESC, CAPS, an arrow) is pressed on its keyboard,
 * as the Full keyboard's is, labelled as in SPLIT, and lit while it's on, or while the
 * machine lights it ([machineLit], the Atari's CAPS: [com.rainbowdev.pocket.core.KeyboardNow.lit]).
 * A key this machine lacks (CAPS on a II+) is an empty cell.
 */
@Composable
private fun WordsStrip(
    left: Boolean,
    words: WordsInput,
    letters: StripLetters,
    family: KeyboardLayout,
    keys: KeyInputHandler,
    machineLit: Set<String>,
    width: Dp,
    onHaptic: () -> Unit,
    bottom: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) = WordsOff(off = !words.running) {
    val shown = wordsKeys(words.layer, left, letters.layout, family.keys).map { if (keys.isSupported(it)) it else NONE }
    StripFrame(width, shown, key = { action ->
        if (action.isCharacter()) {
            KeyCell(action, KeyTouch.Tap { onHaptic(); words.press(action[0]) }, big = true)
        } else {
            KeyCell(
                family.keys.splitLabel(action),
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
