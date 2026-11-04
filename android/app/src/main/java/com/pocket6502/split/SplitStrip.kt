package com.pocket6502.split

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.strips.KeyCell
import com.pocket6502.input.strips.KeyLook
import com.pocket6502.input.strips.KeyTouch
import com.pocket6502.input.strips.StripFrame
import com.pocket6502.input.strips.isCharacter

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
    family: AppleKeyboardFamily,
    width: Dp,
    cancellation: Int,
    onHaptic: () -> Unit
) {
    @Composable
    fun RowScope.Key(action: String, look: KeyLook, big: Boolean = false) {
        val lamp = SplitKeys.holdsForNext(action) || action == "CAPS"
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
        splitKeys(split.layer, left, family),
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
