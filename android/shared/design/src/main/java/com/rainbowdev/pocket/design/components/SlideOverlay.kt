package com.rainbowdev.pocket.design.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key

@Composable
fun SlideOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        HoldsFocus(content)
    }
}

@Composable
fun <T : Any> SlideOverlay(
    target: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    val last = remember { mutableStateOf(target) }
    if (target != null) last.value = target
    AnimatedVisibility(
        visible = target != null,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier
    ) {
        last.value?.let { shown -> HoldsFocus { content(shown) } }
    }
}

/**
 * A screen over the game takes the focus, its first item framed for a
 * controller's d-pad, and keeps it while it's up: the d-pad can't wander to
 * what's behind it. Only in d-pad (keyboard) mode, and once it has slid in,
 * or as a d-pad is first used over it. Opened by touch, nothing takes
 * focus, so a text field on it (the library's SEARCH) never pops the
 * keyboard up.
 *
 * The d-pad moves through it in the TAB key's order (user's choice): ▼ ▶
 * the next item, ▲ ◀ the one before, row by row, left to right, through
 * every pane; never diagonally, and nothing side by side out of reach. A
 * widget that takes arrows itself (the library's grid, a slider, a text
 * field's cursor) has them first. It stops at the first and last item.
 */
@Composable
private fun AnimatedVisibilityScope.HoldsFocus(content: @Composable () -> Unit) {
    val first = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    val focusManager = LocalFocusManager.current
    val inPlace = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
    Box(
        Modifier
            // The arrows nothing inside took: the TAB order's next or previous item.
            .onKeyEvent { event ->
                val step = tabOrderStep(event)?.takeIf { event.type == KeyEventType.KeyDown } ?: return@onKeyEvent false
                focusManager.moveFocus(step)
                true
            }
            .focusRequester(first)
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
    ) {
        content()
    }
    LaunchedEffect(inputMode, inPlace) {
        if (inputMode == InputMode.Keyboard && inPlace) first.requestFocus(FocusDirection.Enter)
    }
}

/** The TAB order's step an arrow key [event] makes: ▼ ▶ next, ▲ ◀ previous; null for any other key. */
private fun tabOrderStep(event: KeyEvent): FocusDirection? = when (event.key) {
    Key.DirectionDown, Key.DirectionRight -> FocusDirection.Next
    Key.DirectionUp, Key.DirectionLeft -> FocusDirection.Previous
    else -> null
}
