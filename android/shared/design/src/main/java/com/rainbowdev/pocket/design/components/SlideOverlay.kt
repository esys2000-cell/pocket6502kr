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
import android.util.Log
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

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
 * what's behind it. Only in d-pad (keyboard) mode, and once it has slid in
 * (sliding, it's still off the screen, where no item can be found to take
 * it), or as a d-pad is first used over it. Opened by touch, nothing takes
 * focus, so a text field on it (the library's SEARCH) never pops the
 * keyboard up.
 */
@Composable
private fun AnimatedVisibilityScope.HoldsFocus(content: @Composable () -> Unit) {
    val first = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    val inPlace = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
    Box(
        Modifier
            // DIAGNOSTIC (temporary): what reaches a screen over the game, for the library's d-pad.
            .onPreviewKeyEvent { Log.d(FOCUS_TAG, "key ${it.key} ${it.type} reached the screen"); false }
            .focusRequester(first)
            .focusProperties { onExit = { Log.d(FOCUS_TAG, "focus wants out: cancelled"); cancelFocusChange() } }
            .onFocusChanged { Log.d(FOCUS_TAG, "screen focus: hasFocus=${it.hasFocus} isFocused=${it.isFocused}") }
            .focusGroup()
    ) {
        content()
    }
    LaunchedEffect(inputMode, inPlace) {
        Log.d(FOCUS_TAG, "screen up: inputMode=$inputMode inPlace=$inPlace")
        if (inputMode == InputMode.Keyboard && inPlace) {
            val taken = first.requestFocus(FocusDirection.Enter)
            Log.d(FOCUS_TAG, "screen asked for the focus: taken=$taken")
        }
    }
}

/** DIAGNOSTIC (temporary): the log tag for the screens' focus. */
private const val FOCUS_TAG = "PocketFocus"
