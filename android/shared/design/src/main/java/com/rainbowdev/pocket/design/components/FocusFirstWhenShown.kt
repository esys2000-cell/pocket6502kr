package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * A pane that appears in place of another (the library's online pane): in
 * d-pad mode it takes the focus at its first item as it shows, so a
 * controller isn't left on what it replaced. In touch mode nothing takes
 * focus, so a text field on it never pops the keyboard up.
 */
fun Modifier.focusFirstWhenShown(): Modifier = composed {
    val first = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(Unit) {
        if (inputMode == InputMode.Keyboard) first.requestFocus(FocusDirection.Enter)
    }
    focusRequester(first).focusGroup()
}
