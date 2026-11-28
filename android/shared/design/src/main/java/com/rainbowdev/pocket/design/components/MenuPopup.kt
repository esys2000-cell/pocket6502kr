package com.rainbowdev.pocket.design.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.onPreviewKeyEvent

/**
 * The app's drop-down menu (the toolbar's SYS, SAVES… and every other).
 * A menu is a window of its own, whose keys the activity never sees: it
 * hands a controller's keys to the app's controller handling first
 * ([passesControllerKeys]), so START + SELECT work there too, and a lone
 * START isn't turned by Android into a press on what's framed. Every menu is
 * this one (ControllerGuardsTest).
 */
@Composable
fun MenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.passesControllerKeys(),
        content = content
    )
}

/**
 * The app's controller handling, for a key that reaches a window of its own
 * (a menu, a popup): true when it's taken there (START and SELECT, the
 * chord). Provided by the activity; null elsewhere (a preview, a test).
 */
val LocalControllerKeys = compositionLocalOf<((AndroidKeyEvent) -> Boolean)?> { null }

/** A window of its own's content: a controller's keys go to [LocalControllerKeys] first. */
fun Modifier.passesControllerKeys(): Modifier = composed {
    val keys = LocalControllerKeys.current ?: return@composed Modifier
    onPreviewKeyEvent { keys(it.nativeKeyEvent) }
}
