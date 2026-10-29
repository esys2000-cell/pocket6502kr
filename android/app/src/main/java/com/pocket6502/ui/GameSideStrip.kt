package com.pocket6502.ui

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
import com.pocket6502.custominput.CustomInputProfile
import com.pocket6502.custominput.CustomInputStrip
import com.pocket6502.custominput.CustomSide
import com.pocket6502.input.KeyInputHandler
import com.pocket6502.input.KeyboardViewportSide
import com.pocket6502.input.ViewportKeyboard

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
 * (TOUCHSCREEN), else that side's half of the split keyboard.
 */
@Composable
internal fun GameSideStrip(
    left: Boolean,
    customProfile: CustomInputProfile?,
    screenLayout: ScreenLayoutState,
    keys: KeyInputHandler,
    width: Dp,
    blank: Boolean = false
) {
    val modifier = Modifier.width(width).clipToBounds()
    if (blank) {
        Box(modifier.fillMaxHeight().background(Color.Black))
    } else if (customProfile != null) {
        CustomInputStrip(
            profile = customProfile,
            side = if (left) CustomSide.LEFT else CustomSide.RIGHT,
            onKeyDown = keys::pressKey,
            onKeyUp = keys::releaseKey,
            onPaddleButtonChange = keys::setPaddleButtonMaskSource,
            onPaddleAxesChange = keys::setPaddleAxesSource,
            onPaddleAxesRelease = keys::releasePaddleAxesSource,
            cancellationKey = keys.cancellationEpoch,
            modifier = modifier
        )
    } else {
        ViewportKeyboard(
            side = if (left) KeyboardViewportSide.LEFT else KeyboardViewportSide.RIGHT,
            layout = screenLayout.layout,
            camera = if (left) screenLayout.leftCamera else screenLayout.rightCamera,
            activeActions = keys.activeKeyboardActions,
            onCameraChange = { if (left) screenLayout.leftCamera = it else screenLayout.rightCamera = it },
            onKeyDown = keys::pressKey,
            onKeyUp = keys::releaseKey,
            cancellationKey = keys.cancellationEpoch,
            modifier = modifier
        )
    }
}
