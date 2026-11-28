package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.theme.phosphorClickable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.PasteEncoder
import com.rainbowdev.pocket.design.LocalMachineTerms
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.input.PasteText
import com.rainbowdev.pocket.input.PasteUi
import com.rainbowdev.pocket.input.PreparedPaste

/** PASTE's preview: the clipboard's [text], read by the [encoder] of the machine running when PASTE was tapped. */
data class PastePreview(val text: String, val encoder: PasteEncoder)

/**
 * INPUT → PASTE: shows what the clipboard will type before anything is sent,
 * read by the running machine's [encoder]. Its switch, if it has one
 * ([PasteEncoder.switch]: UPPERCASE, CAPITALS ARE SHIFTED), starts as it says.
 */
@Composable
fun PasteDialog(
    clipboardText: String,
    encoder: PasteEncoder,
    onPaste: (PreparedPaste) -> Unit,
    onDismiss: () -> Unit
) {
    val switch = encoder.switch
    var switchOn by remember(encoder) { mutableStateOf(switch?.startsOn == true) }
    val prepared = remember(clipboardText, encoder, switchOn) {
        PasteText.prepare(clipboardText, switchOn, encoder)
    }
    val tooLong = prepared.charCount > PasteText.MAX_CHARS
    val canPaste = prepared.charCount > 0 && !tooLong
    val maxPreviewHeight = (LocalConfiguration.current.screenHeightDp * 0.35f).dp
    val machine = LocalMachineTerms.current.machineInFull.uppercase()

    ConfirmDialog(
        title = "PASTE",
        titleColor = PocketTheme.colors.PhosphorBright,
        confirmLabel = "PASTE",
        content = {
            Column(modifier = Modifier.widthIn(max = 420.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxPreviewHeight)
                        .background(androidx.compose.ui.graphics.Color.Black)
                        .border(1.dp, PocketTheme.colors.Divider)
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp)
                ) {
                    prepared.previewLines.forEach { line ->
                        Text(
                            text = line.ifEmpty { " " },
                            color = PocketTheme.colors.Phosphor,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (prepared.lineCount > prepared.previewLines.size) {
                        Text(
                            text = "... ${prepared.lineCount - prepared.previewLines.size} MORE LINES",
                            color = PocketTheme.colors.PhosphorMuted,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                PasteInfo("${prepared.charCount} CHARACTERS · ${prepared.lineCount} LINES")
                if (prepared.convertedCount > 0) {
                    PasteInfo("${prepared.convertedCount} CHANGED TO PLAIN TEXT (QUOTES, DASHES, TABS)")
                }
                if (prepared.droppedCount > 0) {
                    PasteInfo("${prepared.droppedCount} LEFT OUT (NO $machine EQUIVALENT)")
                }
                if (prepared.unknownCodes.isNotEmpty()) {
                    val which = prepared.unknownCodes.take(3).joinToString(" ") +
                        if (prepared.unknownCodes.size > 3) "..." else ""
                    PasteInfo("! LEFT OUT, NO SUCH $machine CODE: $which", warning = true)
                }
                if (prepared.longLines.isNotEmpty()) {
                    val which = prepared.longLines.take(3).joinToString(", ") +
                        if (prepared.longLines.size > 3) "..." else ""
                    Box(Modifier.hintTarget(HintTarget.DIALOG_PASTE_WARNING)) {
                        PasteInfo(
                            "! LINE $which OVER ${encoder.maxLineLength} CHARACTERS: BASIC WILL CUT IT SHORT",
                            warning = true
                        )
                    }
                }
                if (prepared.charCount == 0) {
                    PasteInfo("! NOTHING THE $machine CAN TYPE", warning = true)
                }
                if (tooLong) {
                    PasteInfo("! TOO LONG: MAX ${PasteText.MAX_CHARS} CHARACTERS", warning = true)
                }
                if (switch != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .phosphorClickable { switchOn = !switchOn }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (switchOn) "[X] " else "[ ] ") + switch.label,
                            color = PocketTheme.colors.PhosphorBright,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                }
            }
        },
        onConfirm = { if (canPaste) onPaste(prepared) },
        onDismiss = onDismiss,
        confirmEnabled = canPaste
    )
}

@Composable
private fun PasteInfo(text: String, warning: Boolean = false) {
    Text(
        text = text,
        color = if (warning) PocketTheme.colors.Warning else PocketTheme.colors.Phosphor,
        fontFamily = PocketTheme.fontFamily,
        fontSize = 12.sp
    )
}

/** Shown over the game while a paste types; tapping it cancels. */
@Composable
fun PasteProgressBar(paste: PasteUi, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PocketTheme.colors.Panel.copy(alpha = 0.92f))
            .border(1.dp, PocketTheme.colors.Divider)
            .phosphorClickable(onClick = onCancel)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PASTING ${paste.typed} / ${paste.total}  ·  TAP TO CANCEL",
            color = PocketTheme.colors.PhosphorBright,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 12.sp
        )
    }
}
