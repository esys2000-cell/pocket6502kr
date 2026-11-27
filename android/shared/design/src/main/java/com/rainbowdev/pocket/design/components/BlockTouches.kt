package com.rainbowdev.pocket.design.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * For full-screen panels drawn over other UI: takes every touch that nothing
 * on the panel uses, so it can't fall through to the toolbar or controls
 * behind (e.g. tapping a greyed-out button or an empty spot). Buttons, lists
 * and sliders on the panel still get their touches first. Touch only: it
 * takes no focus (a controller's d-pad goes to the panel's own buttons) and
 * says nothing to a screen reader.
 */
fun Modifier.blockTouchesBehind(): Modifier =
    // A pointer-input node is what a touch lands on, so the UI behind never gets it; this one does nothing with it.
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent()
        }
    }
