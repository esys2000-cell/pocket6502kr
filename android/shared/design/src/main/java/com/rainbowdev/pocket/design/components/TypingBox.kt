package com.rainbowdev.pocket.design.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.rainbowdev.pocket.design.theme.focusFrame

/**
 * A text box a controller's d-pad passes over like a button, as on a TV
 * (CONTROLLER_NAVIGATION_GUIDE.md): framed when the d-pad is on it, A starts
 * typing (the on-screen keyboard comes up), and the keyboard's Done, B or
 * ▲ ▼ stop, back on the box. Without this, landing on a text box popped the
 * keyboard up and its cursor kept the d-pad. By touch it's any text box: a
 * tap types in it, nothing else changes.
 *
 * [field] draws the text field with the modifier it's given (its own look
 * after it) and calls `done` from its keyboard's Done (instead of clearing
 * the focus, which in d-pad mode would hand it to the screen's first item).
 * [modifier] places the box (its weight, its width). [typeAtOnce]: the box
 * was opened to be typed in (FIND, a new profile's name): by touch typing
 * starts as it shows; with a controller as the box first takes the focus,
 * which the one that opened it gives (a popup names it its [screenEntry]).
 */
@Composable
fun TypingBox(
    modifier: Modifier = Modifier,
    typeAtOnce: Boolean = false,
    field: @Composable (fieldModifier: Modifier, done: () -> Unit) -> Unit
) {
    val box = remember { FocusRequester() }
    val text = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val inputMode = LocalInputModeManager.current.inputMode
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var typing by remember { mutableStateOf(false) }

    fun startTyping() {
        typing = true
        if (text.requestFocus()) keyboard?.show() else typing = false
    }
    fun stopTyping() {
        typing = false
        keyboard?.hide()
        // A controller goes back to the box; by touch nothing keeps the focus.
        if (inputMode == InputMode.Keyboard) box.requestFocus() else focus.clearFocus()
    }

    // Opened to type in: by touch, typing starts at once; with a controller, as the box first takes the
    // focus, which whoever opened it gives (a popup's entry, FIND), so nothing races for the focus.
    var typedAtOnce by remember { mutableStateOf(false) }
    val landings = LocalFocusLandings.current
    LaunchedEffect(Unit) {
        if (typeAtOnce && inputMode == InputMode.Touch) {
            // Once the box is on the screen, its text can take the focus.
            val type = {
                typedAtOnce = true
                startTyping()
            }
            if (landings != null) landings.land { type() } else type()
        }
    }
    // B while typing ends the typing; the next B is the screen's.
    BackHandler(enabled = typing) { stopTyping() }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .inButtonRow()
            .focusRequester(box)
            .onFocusChanged {
                if (it.isFocused && typeAtOnce && !typedAtOnce) {
                    typedAtOnce = true
                    startTyping()
                }
            }
            .focusFrame(interaction)
            .onKeyEvent { event ->
                val starts = event.type == KeyEventType.KeyDown &&
                    TypingRules.on(event.typingPress(), typing) == TypingRules.Then.START_TYPING
                if (starts) startTyping()
                starts
            }
            .focusable(interactionSource = interaction)
    ) {
        field(
            Modifier
                .focusRequester(text)
                // The d-pad can't land in the text itself, only on the box; a touch can.
                .focusProperties { canFocus = typing || inputMode == InputMode.Touch }
                .onFocusChanged { if (!it.isFocused) typing = false }
                .onPreviewKeyEvent { event ->
                    val press = event.typingPress()
                    if (event.type != KeyEventType.KeyDown || TypingRules.on(press, typing) != TypingRules.Then.STOP_AND_MOVE) {
                        return@onPreviewKeyEvent false
                    }
                    stopTyping()
                    focus.moveFocus(if (press == TypingRules.Press.UP) FocusDirection.Up else FocusDirection.Down)
                    true
                },
            ::stopTyping
        )
    }
}

/** A key as typing sees it ([TypingRules]): A (as Android gives it, the d-pad's centre) or ENTER confirms. */
private fun KeyEvent.typingPress(): TypingRules.Press = when (key) {
    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA -> TypingRules.Press.CONFIRM
    Key.DirectionUp -> TypingRules.Press.UP
    Key.DirectionDown -> TypingRules.Press.DOWN
    else -> TypingRules.Press.OTHER
}
