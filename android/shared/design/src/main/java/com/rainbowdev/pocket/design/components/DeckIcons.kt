package com.rainbowdev.pocket.design.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.core.TapeKey

/**
 * A tape deck's keys as icons, drawn as Material draws its own on a 24 × 24
 * grid: Material's core set has play but not stop, rewind or fast-forward,
 * and its extended set is far too big for three icons.
 */
object DeckIcons {
    val PLAY: ImageVector = icon("Play") { moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close() }
    val STOP: ImageVector = icon("Stop") { moveTo(6f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(6f, 18f); close() }
    val REWIND: ImageVector = icon("Rewind") {
        moveTo(11f, 6f); lineTo(2.5f, 12f); lineTo(11f, 18f); close()
        moveTo(20f, 6f); lineTo(11.5f, 12f); lineTo(20f, 18f); close()
    }
    val FORWARD: ImageVector = icon("Forward") {
        moveTo(4f, 6f); lineTo(12.5f, 12f); lineTo(4f, 18f); close()
        moveTo(13f, 6f); lineTo(21.5f, 12f); lineTo(13f, 18f); close()
    }

    /** Each key that latches ([TapeKey.LATCHING]), drawn: the counter's button is the counter itself. */
    val BY_KEY: Map<TapeKey, ImageVector> = mapOf(
        TapeKey.PLAY to PLAY,
        TapeKey.STOP to STOP,
        TapeKey.REWIND to REWIND,
        TapeKey.FORWARD to FORWARD
    )

    init {
        require(BY_KEY.keys == TapeKey.LATCHING.toSet()) { "every key that latches has an icon, and no other" }
    }

    private fun icon(name: String, shape: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name = "Deck.$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(fill = SolidColor(Color.Black), pathBuilder = shape)
            .build()
}
