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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.composed
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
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
                // Its own entry: a popup opened over a screen doesn't claim the screen's.
                val entry = remember { ScreenEntry() }
                CompositionLocalProvider(LocalScreenEntry provides entry) {
                    Column(modifier = Modifier.padding(18.dp).takesControllerFocus(entry), content = content)
                }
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
    // For a controller, one row: ▲ ▼ land on its first answer, ◀ ▶ walk them.
    val row = remember { FocusRow() }
    FlowRow(
        modifier = Modifier.fillMaxWidth().focusRow(row),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = { CompositionLocalProvider(LocalPopupButtons provides row) { content() } }
    )
}

/** The row of answers a [PopupButton] is in, for a controller. */
private val LocalPopupButtons = compositionLocalOf<FocusRow?> { null }

/**
 * A popup takes a controller's focus as it opens (in d-pad mode only), at
 * its [entry] when it names one ([screenEntry]: a box opened to type in,
 * START A PROGRAM's first program), else its first item; by touch nothing
 * takes focus. Whatever has the focus by then doesn't count: Android gives a
 * new window's first item the focus by itself, before the list is drawn
 * (CANCEL). Not before its content is first laid out: a
 * lazy list in it draws its rows in that layout, and until then the first
 * item there is CANCEL. Waited for as the event it is, however long it
 * takes, never as a count of frames.
 */
private fun Modifier.takesControllerFocus(entry: ScreenEntry): Modifier = composed {
    val first = remember { FocusRequester() }
    var laidOut by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(laidOut) {
        if (!laidOut || inputMode != InputMode.Keyboard) return@LaunchedEffect
        if (!entry.claimed || !entry.requester.requestFocus()) first.requestFocus(FocusDirection.Enter)
    }
    onPlaced { laidOut = true }
        .focusRequester(first)
        .focusGroup()
}

/** One answer in [PopupButtons]; its label stays on one line. A [hint] can point at it. */
@Composable
fun PopupButton(label: String, enabled: Boolean = true, hint: HintTarget? = null, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = (hint?.let { Modifier.hintTarget(it) } ?: Modifier)
            .then(LocalPopupButtons.current?.let { Modifier.rowItem(it) } ?: Modifier)
            .focusFrame(interactionSource)
    ) {
        Text(label, fontFamily = PocketTheme.fontFamily, maxLines = 1, softWrap = false)
    }
}

/** Widest a popup gets: room for three buttons and short lines of text. */
private val MAX_WIDTH = 480.dp
/** Space kept between a popup and the screen's edges. */
private val SCREEN_MARGIN = 24.dp
