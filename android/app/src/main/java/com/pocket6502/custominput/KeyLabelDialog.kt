package com.pocket6502.custominput

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

/**
 * Lets the user rename a placed key. Only the label changes; what the key
 * sends ([action]) is shown but can't be edited here.
 */
@Composable
fun KeyLabelDialog(
    action: String,
    initialText: String,
    defaultLabel: String,
    previewWidth: Dp,
    previewHeight: Dp,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialLines = remember(initialText) { KeyLabelRules.lines(initialText) }
    var line1 by remember { mutableStateOf(initialLines.getOrElse(0) { "" }) }
    var line2 by remember { mutableStateOf(initialLines.getOrElse(1) { "" }) }
    var fit by remember { mutableStateOf(KeyLabelFit.NORMAL) }
    val label = KeyLabelRules.fromLines(line1, line2)
    val shownLabel = label.ifBlank { defaultLabel }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        withFrameNanos { }
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun confirm() = onConfirm(label)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(380.dp)
                .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = "KEY LABEL",
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "THIS KEY SENDS:  $action",
                    color = Pocket6502Colors.PhosphorMuted,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        LabelLineField(
                            caption = "LINE 1",
                            value = line1,
                            onValueChange = { line1 = it },
                            imeAction = ImeAction.Next,
                            onIme = { focusManager.moveFocus(FocusDirection.Down) },
                            modifier = Modifier.focusRequester(focusRequester)
                        )
                        Spacer(Modifier.height(6.dp))
                        LabelLineField(
                            caption = "LINE 2",
                            value = line2,
                            onValueChange = { line2 = it },
                            imeAction = ImeAction.Done,
                            onIme = { confirm() }
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "PREVIEW",
                            color = Pocket6502Colors.PhosphorMuted,
                            fontFamily = Pocket6502FontFamily,
                            fontSize = 9.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(previewWidth, previewHeight)
                                .padding(3.dp)
                                .background(Pocket6502Colors.Panel, RoundedCornerShape(7.dp))
                                .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(7.dp))
                        ) {
                            KeyLabel(
                                text = shownLabel,
                                color = Pocket6502Colors.Phosphor.copy(alpha = 0.82f),
                                onFit = { fit = it }
                            )
                        }
                    }
                }
                val warning = when (fit) {
                    KeyLabelFit.NORMAL -> ""
                    KeyLabelFit.SMALL ->
                        "Shown smaller to fit. Shorten the label or widen the key to make it bigger."
                    KeyLabelFit.TRUNCATED ->
                        "Too long for this key. Shorten the label or widen the key."
                }
                if (warning.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "⚠ $warning",
                        color = Pocket6502Colors.Amber,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 9.sp
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = {
                        val defaults = KeyLabelRules.lines(defaultLabel)
                        line1 = defaults.getOrElse(0) { "" }
                        line2 = defaults.getOrElse(1) { "" }
                    }) {
                        Text("RESET", fontFamily = Pocket6502FontFamily)
                    }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onDismiss) {
                        Text("CANCEL", fontFamily = Pocket6502FontFamily)
                    }
                    Button(onClick = { confirm() }) {
                        Text("OK", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelLineField(
    caption: String,
    value: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction,
    onIme: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = caption,
            color = Pocket6502Colors.PhosphorMuted,
            fontFamily = Pocket6502FontFamily,
            fontSize = 9.sp,
            modifier = Modifier.width(48.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = { typed -> onValueChange(limitTypedLine(typed)) },
            singleLine = true,
            textStyle = TextStyle(
                color = Pocket6502Colors.PhosphorBright,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp
            ),
            cursorBrush = SolidColor(Pocket6502Colors.Phosphor),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onNext = { onIme() }, onDone = { onIme() }),
            modifier = modifier
                .weight(1f)
                .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(4.dp))
                .background(Pocket6502Colors.EditorBg, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

/** Drops control characters and caps the line while typing; trimming happens on save. */
private fun limitTypedLine(typed: String): String {
    val printable = typed.filterNot { it.isISOControl() }
    val max = KeyLabelRules.MAX_CHARS_PER_LINE
    if (printable.codePointCount(0, printable.length) <= max) return printable
    return printable.substring(0, printable.offsetByCodePoints(0, max))
}
