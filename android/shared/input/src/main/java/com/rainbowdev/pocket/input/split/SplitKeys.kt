package com.rainbowdev.pocket.input.split

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.input.TouchKeys

/** How a SPLIT key is labelled on [family]'s keyboard ([com.rainbowdev.pocket.core.KeyboardKeys.splitLabel]). */
fun splitLabel(action: String, family: KeyboardLayout): String = family.keys.splitLabel(action)

/**
 * INPUT → SPLIT, the state of its strips: the layer showing. Its keys are
 * pressed through [touch], as the Full keyboard's are: held, tapped to wait
 * for the next key, or held to lock (CTRL, ⇧, C=). All of those are on the
 * letters, with the keys they go with.
 */
class SplitKeys(val touch: TouchKeys) {

    var layer by mutableStateOf(StripLayer.LETTERS)
        private set

    /** The layer key: letters → digits and symbols → the rest → letters. */
    fun nextLayer() { layer = layer.next }
}
