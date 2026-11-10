package com.rainbowdev.pocket.input.split

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.isCharacter
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.input.KeyCell
import com.rainbowdev.pocket.input.KeyLook
import com.rainbowdev.pocket.input.KeyTouch
import com.rainbowdev.pocket.input.StripFrame

/**
 * INPUT → SPLIT, one strip: the keys of [split]'s layer for [family], one per cell,
 * pressed on the Apple's keyboard while touched. Under them, left: ← and SPACE; right:
 * the layer key (named for the layer it goes to) and RETURN. CTRL, ⇧, REPT and CAPS
 * have a light, lit while down.
 */
@Composable
fun SplitStrip(
    left: Boolean,
    split: SplitKeys,
    family: KeyboardLayout,
    width: Dp,
    cancellation: Int,
    onHaptic: () -> Unit
) {
    @Composable
    fun RowScope.Key(action: String, look: KeyLook, big: Boolean = false) {
        val lamp = split.holdsForNext(action) || action == "CAPS"
        KeyCell(
            splitLabel(action, family),
            KeyTouch.Press { split.press(action) },
            look = look,
            big = big,
            lamp = lamp,
            lit = lamp && split.isDown(action),
            cancellation = cancellation
        )
    }
    StripFrame(
        width,
        family.keys.split(split.layer, left),
        key = { action -> if (action.isCharacter()) Key(action, KeyLook.CHARACTER, big = true) else Key(action, KeyLook.MACHINE) },
        bottom = {
            if (left) {
                Key("←", KeyLook.CHARACTER)
                Key("SPC", KeyLook.CHARACTER)
            } else {
                KeyCell(
                    split.layer.next.label,
                    KeyTouch.Tap { onHaptic(); split.nextLayer() },
                    modifier = Modifier.hintTarget(HintTarget.LAYER_KEY)
                )
                Key("RET", KeyLook.ACCENT)
            }
        }
    )
}
