package com.rainbowdev.pocket.input

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget

/** Where SPLIT's and WORDS's letters lie ([LetterLayout]), told to [onChange] each time it changes. */
class StripLetters(initial: LetterLayout, private val onChange: (LetterLayout) -> Unit) {
    var layout by mutableStateOf(initial)
        private set

    /** The next layout, for the strips and [onChange]. */
    fun next() {
        layout = layout.next
        onChange(layout)
    }
}

/**
 * The layer key, under the right strip in SPLIT and WORDS, named for the layer it goes
 * to, [next]. Tapped: [onNextLayer]. Held: the next of [letters]' layouts.
 */
@Composable
fun RowScope.LayerKey(next: StripLayer, letters: StripLetters, onHaptic: () -> Unit, onNextLayer: () -> Unit) {
    KeyCell(
        next.label,
        KeyTouch.TapOrHold(
            onTap = { onHaptic(); onNextLayer() },
            onHold = { onHaptic(); letters.next() }
        ),
        modifier = Modifier.hintTarget(HintTarget.LAYER_KEY)
    )
}
