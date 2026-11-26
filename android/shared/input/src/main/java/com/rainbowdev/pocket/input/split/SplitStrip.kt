package com.rainbowdev.pocket.input.split

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.isCharacter
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.input.KeyCell
import com.rainbowdev.pocket.input.KeyLook
import com.rainbowdev.pocket.input.KeyTouch
import com.rainbowdev.pocket.input.LayerKey
import com.rainbowdev.pocket.input.StripFrame
import com.rainbowdev.pocket.input.StripLetters

/**
 * INPUT → SPLIT, one strip: the keys of [split]'s layer for [family], one per cell, the
 * letters as [letters] lays them, pressed on the Apple's keyboard while touched. Under
 * them, left: the back key ([com.rainbowdev.pocket.core.KeyboardKeys.splitBackKey], ←) and SPACE; right: the layer key ([LayerKey]) and RETURN. The keys that
 * stay down ([TouchKeys.hasLight]) have a light: a dot while down, a bar while locked.
 * A key shows its [fronts] (the C64's graphics), the one a modifier down would type bright.
 */
@Composable
fun SplitStrip(
    left: Boolean,
    split: SplitKeys,
    letters: StripLetters,
    family: KeyboardLayout,
    fronts: KeyFronts,
    /** The keys the machine lights itself ([com.rainbowdev.pocket.core.KeyboardNow.lit]). */
    machineLit: Set<String>,
    width: Dp,
    cancellation: Int,
    onHaptic: () -> Unit
) {
    @Composable
    fun RowScope.Key(action: String, look: KeyLook, big: Boolean = false) {
        val touch = split.touch
        val lamp = touch.hasLight(action)
        KeyCell(
            splitLabel(action, family),
            KeyTouch.Press { touch.press(KeyDef(id = action, text = action, action = action)) },
            look = look,
            big = big,
            lamp = lamp,
            lit = lamp && touch.isLit(action, machineLit),
            locked = touch.isLocked(action),
            front = fronts[action],
            keyDown = touch::isDown,
            cancellation = cancellation,
            modifier = Modifier.hintTarget(HintTarget.WAITING_MODIFIER, enabled = touch.waitsAgain(action))
        )
    }
    StripFrame(
        width,
        family.keys.split(split.layer, left, letters.layout),
        key = { action -> if (action.isCharacter()) Key(action, KeyLook.CHARACTER, big = true) else Key(action, KeyLook.MACHINE) },
        bottom = {
            if (left) {
                Key(family.keys.splitBackKey, KeyLook.CHARACTER)
                Key("SPC", KeyLook.CHARACTER)
            } else {
                LayerKey(split.layer.next, letters, onHaptic, onNextLayer = split::nextLayer)
                Key("RET", KeyLook.ACCENT)
            }
        }
    )
}
