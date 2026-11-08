package com.pocket6502.custominput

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily

/**
 * "Controller found" (CONTROLLER_INPUT_DESIGN.md, Part 3): YES switches to
 * INPUT → CONTROLLER, NO stays. Shown once per controller, ever. Back or a
 * tap outside is NO.
 */
@Composable
fun ControllerFoundDialog(
    controllerName: String?,
    onAnswer: (yes: Boolean) -> Unit
) {
    Dialog(onDismissRequest = { onAnswer(false) }) {
        Surface(
            color = PocketTheme.colors.Panel,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(400.dp)
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "CONTROLLER FOUND",
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold
                )
                if (!controllerName.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = controllerName.uppercase(),
                        color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Use the controller? Switch any time in INPUT → CONTROLLER / TOUCHSCREEN.",
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    Button(onClick = { onAnswer(false) }) {
                        Text("NO", fontFamily = Pocket6502FontFamily)
                    }
                    Button(onClick = { onAnswer(true) }) {
                        Text("YES", fontFamily = Pocket6502FontFamily)
                    }
                }
            }
        }
    }
}
