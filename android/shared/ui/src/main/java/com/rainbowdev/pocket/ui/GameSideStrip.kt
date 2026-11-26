package com.rainbowdev.pocket.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.rainbowdev.pocket.controls.CustomInputProfile
import com.rainbowdev.pocket.controls.CustomInputStrip
import com.rainbowdev.pocket.controls.CustomSide
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.input.KeyInputHandler
import com.rainbowdev.pocket.input.StripLetters
import com.rainbowdev.pocket.input.TouchDial
import com.rainbowdev.pocket.input.TouchMouse
import com.rainbowdev.pocket.input.split.SplitKeys
import com.rainbowdev.pocket.input.split.SplitStrip

/** A toast: [long] stays about 3.5 s, else about 2 s. */
fun Context.toast(text: String, long: Boolean = false) {
    Toast.makeText(this, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}

/** The clipboard's text, or null when it holds none. */
fun Context.clipboardText(): String? =
    getSystemService(ClipboardManager::class.java)
        ?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(this)
        ?.toString()
        ?.takeIf { it.isNotEmpty() }

/**
 * One side of the game picture: black when [blank] (CONTROLLER: the
 * controller plays), the custom controls when [customProfile] is set
 * (TOUCHSCREEN), else that side's half of SPLIT's keys ([split]), its letters as [letters] lays them,
 * with the running machine's key [fronts] and the keys it lights itself ([machineLit]).
 */
@Composable
internal fun GameSideStrip(
    left: Boolean,
    customProfile: CustomInputProfile?,
    split: SplitKeys,
    letters: StripLetters,
    family: KeyboardLayout,
    fronts: KeyFronts,
    machineLit: Set<String>,
    keys: KeyInputHandler,
    touchMouse: TouchMouse,
    touchDial: TouchDial,
    width: Dp,
    onHaptic: () -> Unit,
    blank: Boolean = false
) {
    val modifier = Modifier.width(width).clipToBounds()
    if (blank) {
        Box(modifier.fillMaxHeight().background(Color.Black))
    } else if (customProfile != null) {
        CustomInputStrip(
            profile = customProfile,
            side = if (left) CustomSide.LEFT else CustomSide.RIGHT,
            keyboard = family,
            onKeyDown = keys::pressKey,
            onKeyUp = keys::releaseKey,
            onPaddleButtonChange = { mask, source, pressed, turbo -> keys.setPaddleButtonMaskSource(mask, source, pressed, turbo = turbo) },
            onPaddleAxesChange = keys::setPaddleAxesSource,
            onPaddleAxesRelease = keys::releasePaddleAxesSource,
            touchMouse = touchMouse,
            touchDial = touchDial,
            cancellationKey = keys.cancellationEpoch,
            modifier = modifier
        )
    } else {
        SplitStrip(
            left = left,
            split = split,
            letters = letters,
            family = family,
            fronts = fronts,
            machineLit = machineLit,
            width = width,
            cancellation = keys.cancellationEpoch,
            onHaptic = onHaptic
        )
    }
}
