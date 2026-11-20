package com.rainbowdev.pocket.controls

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.PopupMessage
import com.rainbowdev.pocket.design.theme.PocketTheme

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
    ConfirmDialog(
        title = "CONTROLLER FOUND",
        titleColor = PocketTheme.colors.PhosphorBright,
        content = {
            if (!controllerName.isNullOrBlank()) {
                Text(
                    text = controllerName.uppercase(),
                    color = PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
            }
            PopupMessage("Use the controller? Switch any time in INPUT → CONTROLLER / TOUCHSCREEN.")
        },
        cancelLabel = "NO",
        confirmLabel = "YES",
        onConfirm = { onAnswer(true) },
        onDismiss = { onAnswer(false) }
    )
}
