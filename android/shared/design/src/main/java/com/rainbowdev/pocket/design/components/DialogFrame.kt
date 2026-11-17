package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rainbowdev.pocket.design.hints.PopupHintHost
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/** A popup of choices: [title], then [content] (rows of [DialogItem]). */
@Composable
fun DialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss
    ) {
        // Popups are their own window: hints inside them are drawn here.
        PopupHintHost {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(PocketTheme.colors.PanelRaised)
                .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Up to 4 lines, so a question such as BOOT's "…BOOT will start it
            // from now on." shows whole. The lists below take only the room
            // left (weight, fill = false) and scroll, so their last rows and the
            // buttons stay on a landscape screen; 4 still stops a file name of
            // hundreds of characters ("Move … to which title?") taking it all.
            Text(title, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily, fontSize = 13.sp,
                maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 4.dp))
            content()
        }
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
