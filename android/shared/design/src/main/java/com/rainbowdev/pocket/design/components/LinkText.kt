package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/** Room round a link's words: for a finger, and for a controller's focus frame, drawn inside it. */
private val LINK_PAD_X = 6.dp
private val LINK_PAD_Y = 4.dp

/**
 * Words that do something when tapped (a web address in About, "< ALL
 * TITLES"), with room round them inside the tappable area: a finger has more
 * to hit than the letters, and a controller's focus frame (drawn inside an
 * item's edge) rings the words instead of covering them. Shifted back by
 * that room, so the words still line up with the text around them.
 * [underlined] for a web address.
 */
@Composable
fun LinkText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    underlined: Boolean = false,
    onClick: () -> Unit
) {
    Text(
        text,
        color = color,
        fontSize = fontSize,
        fontFamily = PocketTheme.fontFamily,
        textDecoration = if (underlined) TextDecoration.Underline else null,
        modifier = modifier
            .offset(x = -LINK_PAD_X)
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = LINK_PAD_X, vertical = LINK_PAD_Y)
    )
}
