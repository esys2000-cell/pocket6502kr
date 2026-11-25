package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * One of a row of choices, one of which is in use: [label] in a pill, lit
 * when [chosen]. Tall enough for a finger; screen readers hear it as a
 * radio button.
 */
@Composable
fun ChoicePill(label: String, chosen: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = PILL_HEIGHT)
            .clip(RoundedCornerShape(PILL_HEIGHT / 2))
            .then(if (chosen) Modifier.background(PocketTheme.colors.Phosphor) else Modifier)
            .border(1.dp, if (chosen) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted, RoundedCornerShape(PILL_HEIGHT / 2))
            .phosphorClickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.RadioButton; selected = chosen }
            .padding(horizontal = 14.dp)
    ) {
        Text(
            label,
            color = if (chosen) PocketTheme.colors.Background else PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 12.sp,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** A pill's height: a finger's, near Android's 48 dp, in a row that wraps. */
private val PILL_HEIGHT = 36.dp
