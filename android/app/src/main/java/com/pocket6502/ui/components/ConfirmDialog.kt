package com.pocket6502.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "CONFIRM",
    cancelLabel: String = "CANCEL",
    titleColor: Color = Pocket6502Colors.Error,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        title = title,
        content = {
            Text(
                text = message,
                color = Pocket6502Colors.PhosphorBright,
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

@Composable
fun ConfirmDialog(
    title: String,
    content: @Composable () -> Unit,
    confirmLabel: String = "CONFIRM",
    cancelLabel: String = "CANCEL",
    titleColor: Color = Pocket6502Colors.Error,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Pocket6502Colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.border(
                1.dp,
                Pocket6502Colors.Divider,
                RoundedCornerShape(8.dp)
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = title,
                    color = titleColor,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                content()
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(onClick = onDismiss) {
                        Text(cancelLabel, fontFamily = Pocket6502FontFamily)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = onConfirm, enabled = confirmEnabled) {
                        Text(confirmLabel, fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}
