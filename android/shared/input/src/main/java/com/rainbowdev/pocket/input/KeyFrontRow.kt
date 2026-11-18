package com.rainbowdev.pocket.input

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.FrontMark
import com.rainbowdev.pocket.core.KeyFront
import com.rainbowdev.pocket.core.MarkLook
import com.rainbowdev.pocket.design.theme.PocketTheme

/**
 * What's printed on a key's [front], left to right, as tall as it's given:
 * each glyph in the machine's own pixels, each word in the app's font. A
 * mark is bright while a key that types it is [down] (C= held, its graphic
 * is what the key types next), dim otherwise.
 */
@Composable
fun KeyFrontRow(front: KeyFront, down: (String) -> Boolean, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        front.marks.forEach { mark -> Mark(mark, if (mark.isNext(down)) PocketTheme.colors.PhosphorBright else PocketTheme.colors.PhosphorDim) }
    }
}

@Composable
private fun Mark(mark: FrontMark, colour: Color) {
    when (val look = mark.look) {
        is MarkLook.Glyph -> Canvas(Modifier.fillMaxHeight().aspectRatio(1f)) {
            val pixel = Size(size.width / GLYPH_SIZE, size.height / look.rows.size)
            look.rows.forEachIndexed { y, row ->
                for (x in 0 until GLYPH_SIZE) {
                    if (row and (0x80 shr x) != 0) drawRect(colour, Offset(x * pixel.width, y * pixel.height), pixel)
                }
            }
        }
        is MarkLook.Word -> BasicText(
            text = look.text,
            maxLines = 1,
            style = TextStyle(color = colour, fontFamily = PocketTheme.fontFamily, textAlign = TextAlign.Center),
            autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 9.sp, stepSize = 1.sp)
        )
    }
}

/** A glyph's width in pixels ([MarkLook.Glyph]: 8 a row). */
private const val GLYPH_SIZE = 8
