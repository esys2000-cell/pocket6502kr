package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.PopupHintHost
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.focusFrame

/**
 * What every popup shares: its own window, up to [MAX_WIDTH] wide and never
 * past the screen's edges, on a [background] panel with a [border]. The
 * popups are built from it: [ConfirmDialog] (a question), [NoticeDialog]
 * (something to read, with OK) and [DialogFrame] (a list of choices), each
 * laying out its [content] from [PopupTitle], [PopupBody] and [PopupButtons].
 */
@Composable
fun PopupFrame(
    onDismiss: () -> Unit,
    background: Color = PocketTheme.colors.Panel,
    border: Color = PocketTheme.colors.Divider,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Popups are their own window: hints inside them are drawn here, and
        // none points behind it while it's open.
        PopupHintHost {
            Surface(
                color = background,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .padding(SCREEN_MARGIN)
                    .widthIn(max = MAX_WIDTH)
                    .border(1.dp, border, RoundedCornerShape(8.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), content = content)
            }
        }
    }
}

/**
 * A popup's title: up to 4 lines, so a question such as BOOT's "…BOOT will
 * start it from now on." shows whole, while a file name of hundreds of
 * characters ("Move … to which title?") can't take the whole popup.
 */
@Composable
fun PopupTitle(text: String, color: Color = PocketTheme.colors.PhosphorBright) {
    Text(
        text = text,
        color = color,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * The part of a popup between its title and its buttons. It takes only the
 * height they leave, and scrolls when the popup is taller than the screen,
 * so the title and the buttons always show.
 */
@Composable
fun ColumnScope.PopupBody(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
        content = content
    )
}

/**
 * A popup's answers, on the right. A button that doesn't fit on the row goes
 * onto a second one, never squashed or cut off.
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
fun PopupButtons(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

/** One answer in [PopupButtons]; its label stays on one line. A [hint] can point at it. */
@Composable
fun PopupButton(label: String, enabled: Boolean = true, hint: HintTarget? = null, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = (hint?.let { Modifier.hintTarget(it) } ?: Modifier).focusFrame(interactionSource)
    ) {
        Text(label, fontFamily = PocketTheme.fontFamily, maxLines = 1, softWrap = false)
    }
}

/** Widest a popup gets: room for three buttons and short lines of text. */
private val MAX_WIDTH = 480.dp
/** Space kept between a popup and the screen's edges. */
private val SCREEN_MARGIN = 24.dp
