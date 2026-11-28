package com.rainbowdev.pocket.library

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.ButtonRow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme

/**
 * The top bar of the list or the grid while rows or cards are selected:
 * "[count] SELECTED", then [actions] (the list's RENAME), DELETE and
 * CANCEL. DELETE waits while [busy] and needs [canDelete]. For a
 * controller the buttons are one row ([ButtonRow]), [actions]' too.
 */
@Composable
internal fun SelectionBar(
    count: Int,
    hint: HintTarget,
    busy: Boolean,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    ButtonRow(modifier = Modifier.fillMaxWidth().height(32.dp).hintTarget(hint)) {
        Text(
            text = "$count SELECTED",
            color = PocketTheme.colors.PhosphorBright,
            fontSize = 10.sp,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        actions()
        SmallButton("DELETE", enabled = canDelete && !busy, modifier = Modifier, onClick = onDelete)
        Spacer(modifier = Modifier.width(6.dp))
        SmallButton("CANCEL", modifier = Modifier, onClick = onCancel)
    }
}
