package com.pocket6502.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocket6502.hints.PopupHintHost
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "CONFIRM",
    cancelLabel: String = "CANCEL",
    titleColor: Color = PocketTheme.colors.Error,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        title = title,
        content = {
            Text(
                text = message,
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily
            )
        },
        confirmLabel = confirmLabel,
        cancelLabel = cancelLabel,
        titleColor = titleColor,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * The app's yes/no popup. [extraLabel] adds a third button between cancel
 * and confirm (e.g. SKIP).
 *
 * Fits any screen: up to [MAX_WIDTH] wide (wider than Android's default
 * popup, so three buttons fit in a row on a phone held sideways), never
 * past the screen's edges. The title and buttons always show; the content
 * between them scrolls when the popup is taller than the screen. A button
 * that doesn't fit on the row goes onto a second one, never squashed or
 * cut off, and each label stays on one line.
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
fun ConfirmDialog(
    title: String,
    content: @Composable () -> Unit,
    confirmLabel: String = "CONFIRM",
    cancelLabel: String = "CANCEL",
    titleColor: Color = PocketTheme.colors.Error,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    extraLabel: String? = null,
    onExtra: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Popups are their own window: hints inside them are drawn here, and
        // none points behind it while it's open.
        PopupHintHost {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .padding(SCREEN_MARGIN)
                .widthIn(max = MAX_WIDTH)
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    color = titleColor,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                // Takes only the height left after the title and buttons.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    content()
                }
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DialogButton(cancelLabel, onDismiss)
                    extraLabel?.let { DialogButton(it, onExtra) }
                    DialogButton(confirmLabel, onConfirm, confirmEnabled)
                }
            }
        }
        }
    }
}

/** Widest a popup gets: room for three buttons and short lines of text. */
private val MAX_WIDTH = 480.dp
/** Space kept between a popup and the screen's edges. */
private val SCREEN_MARGIN = 24.dp

@Composable
private fun DialogButton(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled) {
        Text(label, fontFamily = Pocket6502FontFamily, maxLines = 1, softWrap = false)
    }
}
