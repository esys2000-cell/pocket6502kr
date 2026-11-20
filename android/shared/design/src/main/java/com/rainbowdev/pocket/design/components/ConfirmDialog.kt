package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme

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
        content = { PopupMessage(message) },
        confirmLabel = confirmLabel,
        cancelLabel = cancelLabel,
        titleColor = titleColor,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * The app's question popup: CANCEL and [confirmLabel], and [extraLabel] as a
 * third answer between them (e.g. SKIP). On a [PopupFrame], so it fits any
 * screen, and [content] scrolls when it's taller than the screen.
 *
 * While [busy] (what an answer started is still running), no answer can be
 * given; [confirmEnabled] holds back only the confirming one.
 */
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
    busy: Boolean = false,
    extraLabel: String? = null,
    /** A hint that points at the [extraLabel] answer. */
    extraHint: HintTarget? = null,
    onExtra: () -> Unit = {}
) {
    PopupFrame(onDismiss = onDismiss) {
        PopupTitle(title, titleColor)
        Spacer(Modifier.height(8.dp))
        PopupBody { content() }
        Spacer(Modifier.height(14.dp))
        PopupButtons {
            PopupButton(cancelLabel, enabled = !busy, onClick = onDismiss)
            extraLabel?.let { PopupButton(it, enabled = !busy, hint = extraHint, onClick = onExtra) }
            PopupButton(confirmLabel, enabled = confirmEnabled && !busy, onClick = onConfirm)
        }
    }
}

/**
 * Something to read, with one button ([okLabel]) that closes it: a problem
 * (the default, in the error colour), or news. [content] scrolls when it's
 * taller than the screen.
 */
@Composable
fun NoticeDialog(
    title: String,
    content: @Composable () -> Unit,
    onDismiss: () -> Unit,
    titleColor: Color = PocketTheme.colors.Error,
    border: Color = PocketTheme.colors.Error,
    okLabel: String = "OK"
) {
    PopupFrame(onDismiss = onDismiss, border = border) {
        PopupTitle(title, titleColor)
        Spacer(Modifier.height(8.dp))
        PopupBody { content() }
        Spacer(Modifier.height(14.dp))
        PopupButtons { PopupButton(okLabel, onClick = onDismiss) }
    }
}

/** [NoticeDialog] with [message] as its text. */
@Composable
fun NoticeDialog(title: String, message: String, onDismiss: () -> Unit) {
    NoticeDialog(title = title, content = { PopupMessage(message) }, onDismiss = onDismiss)
}

/** A popup's text, in its own colours. */
@Composable
fun PopupMessage(text: String) {
    Text(text = text, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily)
}
