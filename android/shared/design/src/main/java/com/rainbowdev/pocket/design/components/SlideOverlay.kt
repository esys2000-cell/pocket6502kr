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
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.composed
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * A screen over the game (the library, SAVE STATES, ROM SETUP…), sliding
 * down from the top while [visible]; it takes a controller's focus and keeps
 * it ([HoldsFocus]).
 */
@Composable
fun SlideOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    SlideIn(visible, modifier) { HoldsFocus(content) }
}

/**
 * Something that slides down from the top while [visible] but is part of
 * the game screen, not a screen over it (the Full keyboard): it never takes
 * a controller's focus, which stays with the game and the bottom bar.
 */
@Composable
fun SlideIn(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { -it }),
        exit = slideOutVertically(targetOffsetY = { -it }),
        modifier = modifier,
        content = content
    )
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
    val entry = remember { ScreenEntry() }
    val inputMode = LocalInputModeManager.current.inputMode
    val inPlace = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
    // Where the screen says a controller enters it (the library: its cards), else its first item.
    fun enter() {
        if (!entry.claimed || !entry.requester.requestFocus()) first.requestFocus(FocusDirection.Enter)
    }
    // The screen had the focus and lost it: the item that had it went away (a row moved to another
    // list, a list replaced by the next folder's). Its own landings come first (FocusLandings).
    val landings = rememberFocusLandings()
    var losses by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    Box(
        Modifier
            .focusRequester(first)
            .onFocusChanged {
                if (holding && !it.hasFocus) losses++
                holding = it.hasFocus
            }
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
    ) {
        CompositionLocalProvider(LocalScreenEntry provides entry, LocalFocusLandings provides landings) { content() }
    }
    LaunchedEffect(inputMode, inPlace) {
        if (inputMode == InputMode.Keyboard && inPlace) enter()
    }
    RunFocusLandings(landings)
    // The safety net under the screen's own landings: once none is under way, however long they took,
    // if nothing has the focus the screen gives it again, so a controller is never left on nothing.
    LaunchedEffect(losses) {
        if (losses == 0 || inputMode != InputMode.Keyboard || !inPlace) return@LaunchedEffect
        snapshotFlow { landings.underWay }.first { !it }
        if (!holding) enter()
    }
}

/**
 * Where a controller enters a screen over the game or a popup, when it
 * says (the library: its cards, not the drive panel's first button; START
 * A PROGRAM: the first program, not CANCEL); claimed with [screenEntry].
 * Unclaimed, it enters at the first item.
 */
class ScreenEntry internal constructor() {
    internal val requester = FocusRequester()
    internal var claimed = false
}

internal val LocalScreenEntry = compositionLocalOf<ScreenEntry?> { null }

/** Here is where a controller enters this screen over the game or popup (one place each); before the place's own focus. */
fun Modifier.screenEntry(): Modifier = composed {
    val entry = LocalScreenEntry.current ?: return@composed Modifier
    entry.claimed = true
    focusRequester(entry.requester)
}
