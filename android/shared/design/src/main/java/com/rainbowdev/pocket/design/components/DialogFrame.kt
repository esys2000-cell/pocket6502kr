package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * A popup of choices on a [PopupFrame]: [title], then [content] (rows of
 * [DialogItem]), on a raised panel so the rows stand out, then CANCEL, which
 * every menu ends with ([onDismiss], as Back or a tap outside), and any
 * [actions] of its own beside it. A list in it takes only the room left
 * (`weight(1f, fill = false)`) and scrolls itself, so its last rows and the
 * buttons stay on a landscape screen.
 */
@Composable
fun DialogFrame(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable FlowRowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    PopupFrame(onDismiss = onDismiss, background = PocketTheme.colors.PanelRaised, border = PocketTheme.colors.PhosphorDim) {
        PopupTitle(title)
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        Spacer(Modifier.height(12.dp))
        PopupButtons {
            PopupButton("CANCEL", onClick = onDismiss)
            actions()
        }
    }
}

/** One choice in a [DialogFrame]: [label], and a line under it ([sub]). */
@Composable
fun DialogItem(label: String, sub: String? = null, color: Color = PocketTheme.colors.Phosphor, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(PocketTheme.colors.Panel)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, color = color, fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 9.sp, maxLines = 1)
    }
}

/**
 * One of a list of choices in a [DialogFrame], one of which is in use:
 * [label] after ● when [chosen], ○ when not, and a line under it ([sub]).
 */
@Composable
fun DialogChoice(label: String, sub: String? = null, chosen: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(PocketTheme.colors.Panel)
            .phosphorClickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.RadioButton; selected = chosen }
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text((if (chosen) "● " else "○ ") + label, color = if (chosen) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, color = PocketTheme.colors.PhosphorMuted, fontFamily = PocketTheme.fontFamily, fontSize = 9.sp,
            maxLines = 1, modifier = Modifier.padding(start = 16.dp))
    }
}
