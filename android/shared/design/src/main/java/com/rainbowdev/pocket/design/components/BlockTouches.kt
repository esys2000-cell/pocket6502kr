package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/**
 * For full-screen panels drawn over other UI: takes every tap that nothing on
 * the panel uses, so it can't fall through to the toolbar or controls behind
 * (e.g. tapping a greyed-out button or an empty spot). Buttons, lists and
 * sliders on the panel still get their taps first.
 */
fun Modifier.blockTouchesBehind(): Modifier = composed {
    clickable(
        indication = null,
        interactionSource = remember { MutableInteractionSource() }
    ) { }
}
