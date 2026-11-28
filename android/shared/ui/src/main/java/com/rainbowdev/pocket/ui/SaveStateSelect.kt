package com.rainbowdev.pocket.ui

import androidx.compose.foundation.background
import com.rainbowdev.pocket.design.components.MenuPopup
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.components.CommandMenuItem
import com.rainbowdev.pocket.design.components.CommandMenuSectionHeader
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.saves.GameBookmark
import com.rainbowdev.pocket.saves.SaveStatePicks
import com.rainbowdev.pocket.saves.SaveStatePicks.Rule

/**
 * SELECT's PICK… menu: each rule ticks the saves it matches, replacing the
 * ticks, so the user sees what would go before anything is deleted. Rules
 * never pick AUTOSAVE SESSION ([SaveStatePicks]).
 */
@Composable
internal fun SaveStatePickMenu(
    expanded: Boolean,
    onPick: (Rule) -> Unit,
    onDismiss: () -> Unit
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
    MenuPopup(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .heightIn(max = maxHeight)
            .background(PocketTheme.colors.Panel)
            .border(1.dp, PocketTheme.colors.Divider)
    ) {
        // One game's saves: FIND them first (the list's search), then ALL.
        CommandMenuSectionHeader("SAVED MORE THAN")
        CommandMenuItem("30 DAYS AGO") { onPick(Rule.OlderThan(30)) }
        CommandMenuItem("90 DAYS AGO") { onPick(Rule.OlderThan(90)) }
        CommandMenuItem("1 YEAR AGO") { onPick(Rule.OlderThan(365)) }
        CommandMenuSectionHeader("EACH GAME: ALL BUT")
        CommandMenuItem("THE NEWEST 1") { onPick(Rule.KeepNewest(1)) }
        CommandMenuItem("THE NEWEST 3") { onPick(Rule.KeepNewest(3)) }
    }
}

/** DELETE (n) in SELECT: one question for all of them, listing them by game. */
@Composable
internal fun DeleteStatesDialog(
    saves: List<GameBookmark>,
    sessionId: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val byGame = saves.filter { it.id != sessionId }.groupingBy(SaveStatePicks::gameOf).eachCount()
        .toList().sortedBy { it.first.lowercase() }
    val includesSession = sessionId != null && saves.any { it.id == sessionId }
    val maxMessageHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    ConfirmDialog(
        title = if (saves.size == 1) "DELETE 1 SAVE STATE?" else "DELETE ${saves.size} SAVE STATES?",
        content = {
            Column(Modifier.heightIn(max = maxMessageHeight).verticalScroll(rememberScrollState())) {
                if (includesSession) {
                    Text(
                        "Including AUTOSAVE SESSION: there'll be nothing to CONTINUE.",
                        color = PocketTheme.colors.Amber,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 11.sp
                    )
                }
                byGame.forEach { (game, count) ->
                    Text(
                        "$count × $game",
                        color = PocketTheme.colors.PhosphorBright,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = 11.sp
                    )
                }
                Text(
                    "This can't be undone.",
                    color = PocketTheme.colors.PhosphorDim,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 10.sp
                )
            }
        },
        confirmLabel = "DELETE",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/** The tick box on a row in SELECT. */
@Composable
internal fun SelectTick(ticked: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        modifier = modifier
            .size(22.dp)
            .background(if (ticked) PocketTheme.colors.Phosphor else PocketTheme.colors.DarkSurface, shape)
            .border(1.5.dp, PocketTheme.colors.Phosphor, shape),
        contentAlignment = Alignment.Center
    ) {
        if (ticked) {
            Text(
                "✓",
                color = PocketTheme.colors.Background,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}
