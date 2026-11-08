package com.pocket6502.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.core.FindState
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

/** Keeps a [FindState] across rotation in `rememberSaveable`. */
val FindStateSaver: Saver<FindState, Any> = listSaver(
    save = { listOf(it.open, it.query) },
    restore = { FindState(open = it[0] as Boolean, query = it[1] as String) }
)

/** Height of the FIND and CLEAR buttons (the library's top-bar buttons). */
private val FIND_BUTTON_HEIGHT = 26.dp

/**
 * The search part of a screen's top bar, the same on every screen.
 *
 * Closed: [closedContent] (the screen's title or counts), then FIND.
 * Open: the box, filling the space, then how many rows match
 * ([shown] of [total], while something is typed), then CLEAR. The list
 * follows what's typed; the keyboard's Search key only hides the keyboard;
 * CLEAR empties and closes the box.
 *
 * Put it in the screen's top [Row]; the screen's own buttons (✕, REFRESH …)
 * go after it.
 */
@Composable
fun RowScope.FindBar(
    find: FindState,
    onChange: (FindState) -> Unit,
    placeholder: String,
    shown: Int,
    total: Int,
    /** For the closed FIND button (e.g. a hint tag). */
    findModifier: Modifier = Modifier,
    closedContent: @Composable RowScope.() -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    LaunchedEffect(find.open) {
        if (find.open) {
            withFrameNanos { }
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    Row(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!find.open) {
            closedContent()
            Spacer(Modifier.weight(1f))
            FindButton("FIND", findModifier) { onChange(find.opened()) }
            return@Row
        }
        BasicTextField(
            value = find.query,
            onValueChange = { onChange(find.typed(it)) },
            singleLine = true,
            textStyle = TextStyle(
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp
            ),
            cursorBrush = SolidColor(PocketTheme.colors.Phosphor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                focus.clearFocus()
            }),
            modifier = Modifier
                .weight(1f)
                .height(FIND_BUTTON_HEIGHT)
                .clip(RoundedCornerShape(5.dp))
                .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(5.dp))
                .background(PocketTheme.colors.EditorBg)
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (find.query.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = PocketTheme.colors.PhosphorDim,
                            fontFamily = Pocket6502FontFamily,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
        if (find.filtering) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$shown / $total",
                color = PocketTheme.colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.width(6.dp))
        FindButton("CLEAR") {
            keyboard?.hide()
            onChange(find.cleared())
        }
    }
}

/** FIND and CLEAR: the library's top-bar button look. */
@Composable
private fun FindButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(FIND_BUTTON_HEIGHT)
            .clip(RoundedCornerShape(5.dp))
            .border(1.dp, PocketTheme.colors.PhosphorMuted, RoundedCornerShape(5.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = PocketTheme.colors.Phosphor,
            fontFamily = Pocket6502FontFamily,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}
