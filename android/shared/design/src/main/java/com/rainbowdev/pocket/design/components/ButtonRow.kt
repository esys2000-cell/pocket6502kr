package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/**
 * Buttons side by side, for a controller a [FocusRow] by construction: every
 * tappable thing drawn in it ([com.rainbowdev.pocket.design.theme.phosphorClickable],
 * [TypingBox], [PopupButton]) joins the row by itself, so none can be
 * forgotten. Use it wherever buttons sit side by side; give it [row] when
 * something outside needs the row (to land on its first button).
 */
@Composable
fun ButtonRow(
    modifier: Modifier = Modifier,
    row: FocusRow = remember { FocusRow() },
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit
) {
    Row(modifier.focusRow(row), horizontalArrangement, verticalAlignment) {
        CompositionLocalProvider(LocalFocusRow provides row) { content() }
    }
}

/** [ButtonRow] for buttons that wrap onto a second line when they don't fit (a game page's actions, a popup's answers). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonFlowRow(
    modifier: Modifier = Modifier,
    row: FocusRow = remember { FocusRow() },
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable FlowRowScope.() -> Unit
) {
    FlowRow(modifier.focusRow(row), horizontalArrangement, verticalArrangement) {
        CompositionLocalProvider(LocalFocusRow provides row) { content() }
    }
}

/** The [ButtonRow] this is drawn in, if any; a popup (its own window) starts without one. */
val LocalFocusRow = compositionLocalOf<FocusRow?> { null }

/** In the [ButtonRow] this is drawn in, if any: what every tappable thing in the app applies, before its own focus. */
fun Modifier.inButtonRow(): Modifier = composed {
    LocalFocusRow.current?.let { Modifier.rowItem(it) } ?: Modifier
}
