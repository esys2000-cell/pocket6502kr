package com.rainbowdev.pocket.words

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import com.rainbowdev.pocket.core.TextGrid
import kotlinx.coroutines.launch

/**
 * INPUT → WORDS over the picture: tap a word in the game's text to put it in the line
 * (text screen only, see [TextGrid.wordAt]), and the word wheel when open. On a
 * machine whose screen has no text to read ([textOnScreen] false), taps aren't
 * taken: they stay the machine's, its mouse's.
 */
@Composable
fun WordsPicture(
    words: WordsInput,
    readScreen: suspend () -> TextGrid?,
    textOnScreen: Boolean,
    onHaptic: () -> Unit,
    /**
     * The point of the picture the player sees at a touch: itself, or what a
     * lens over it shows there (VIEW → MAGNIFIER). A tap picks the word seen.
     */
    seenAt: (Offset) -> Offset = { it }
) {
    val read by rememberUpdatedState(readScreen)
    val haptic by rememberUpdatedState(onHaptic)
    val seen by rememberUpdatedState(seenAt)
    val scope = rememberCoroutineScope()
    if (textOnScreen) {
        Box(
            Modifier.fillMaxSize().pointerInput(words) {
                detectTapGestures { tapped ->
                    val at = seen(tapped)
                    scope.launch {
                        val word = read()?.wordAt(at.x / size.width, at.y / size.height) ?: return@launch
                        haptic()
                        words.pick(word)
                    }
                }
            }
        )
    }
    WordWheel(words, onHaptic)
}
