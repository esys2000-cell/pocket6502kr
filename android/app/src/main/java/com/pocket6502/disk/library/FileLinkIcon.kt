package com.pocket6502.disk.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.PocketTheme
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

/**
 * What a program's file icon shows in PROGRAMS ON DISK (decided 2026-10-27):
 * ✓ (it has a file), ! (several files match, or its file is gone) or ? (no
 * file). The mark, not only the colour, tells them apart, so they read without
 * colour too. A page around them was tried and dropped: too busy at 16 dp.
 */
enum class FileLinkState {
    LINKED, FIX, NO_FILE;

    companion object {
        fun of(link: StartPrograms.Link): FileLinkState = when (link) {
            is StartPrograms.Link.Saved, is StartPrograms.Link.ByName -> LINKED
            is StartPrograms.Link.Several, is StartPrograms.Link.Gone -> FIX
            StartPrograms.Link.None -> NO_FILE
        }
    }
}

/** Its mark's colour and its button's border, from the theme. */
private class FileLinkLook(val color: Color, val border: Color)

@Composable
private fun FileLinkState.look(): FileLinkLook {
    val colors = PocketTheme.colors
    return when (this) {
        FileLinkState.LINKED -> FileLinkLook(colors.Phosphor, colors.PhosphorMuted)
        FileLinkState.FIX -> FileLinkLook(colors.Amber, colors.Amber)
        FileLinkState.NO_FILE -> FileLinkLook(colors.PhosphorMuted, colors.PhosphorMuted)
    }
}

/** The mark on its own, [size] square. Drawn, not a font glyph: the Apple font has none of these. */
@Composable
fun FileLinkIcon(state: FileLinkState, size: Dp, modifier: Modifier = Modifier) {
    val color = state.look().color
    Canvas(modifier.size(size)) { drawFileLink(state, color) }
}

private fun DrawScope.drawFileLink(state: FileLinkState, color: Color) {
    val s = size.minDimension
    val cx = size.width / 2
    val cy = size.height / 2
    val m = s * 0.3f
    val mark = Stroke(width = s * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val dot = s * 0.075f
    when (state) {
        FileLinkState.LINKED -> drawPath(Path().apply {
            moveTo(cx - m, cy); lineTo(cx - m * 0.3f, cy + m * 0.75f); lineTo(cx + m * 1.05f, cy - m * 0.8f)
        }, color, style = mark)
        FileLinkState.FIX -> {
            drawLine(color, Offset(cx, cy - m * 1.15f), Offset(cx, cy + m * 0.35f), mark.width, StrokeCap.Round)
            drawCircle(color, dot, Offset(cx, cy + m))
        }
        FileLinkState.NO_FILE -> {
            // The hook (from lower left, over the top, down to the middle), the stem, the dot.
            val r = m * 0.6f
            val hookY = cy - m * 0.6f
            drawArc(color, startAngle = 200f, sweepAngle = 250f, useCenter = false,
                topLeft = Offset(cx - r, hookY - r), size = Size(r * 2, r * 2), style = mark)
            drawLine(color, Offset(cx, hookY + r), Offset(cx, cy + m * 0.35f), mark.width, StrokeCap.Round)
            drawCircle(color, dot, Offset(cx, cy + m))
        }
    }
}

/**
 * The file icon at the start of a program's row, in a square like ▲ ▼ ✕.
 * A tap opens Start "…" from which file?.
 */
@Composable
internal fun FileLinkButton(link: StartPrograms.Link, program: String, programs: ProgramReader, onClick: () -> Unit) {
    val state = FileLinkState.of(link)
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = Modifier
            .size(TOP_BAR_BUTTON_HEIGHT)
            .clip(shape)
            .border(1.dp, state.look().border, shape)
            .phosphorClickable(onClick = onClick)
            .semantics { contentDescription = spokenLink(program, link, programs) },
        contentAlignment = Alignment.Center
    ) {
        FileLinkIcon(state, 16.dp)
    }
}

/** For screen readers: what the icon means and what a tap does. */
private fun spokenLink(program: String, link: StartPrograms.Link, programs: ProgramReader): String = when (link) {
    is StartPrograms.Link.Saved -> "$program starts from ${link.file.file}, ${programs.typeLabel(link.file.type)}. Tap to change."
    is StartPrograms.Link.ByName -> "$program starts from ${link.file.file}, found by name. Tap to change."
    is StartPrograms.Link.Several -> "$program: ${link.files.size} files match. Tap to pick one."
    is StartPrograms.Link.Gone -> "$program: its file ${link.file.file} is no longer on disk. Tap to pick another."
    StartPrograms.Link.None -> "$program has no file. Tap to pick one."
}

/** The one line under ON THE CARD that explains the three icons. */
@Composable
internal fun FileLinkKey(modifier: Modifier = Modifier) {
    val icon = 12.sp
    val text = buildAnnotatedString {
        appendInlineContent("linked"); append(" linked  ")
        appendInlineContent("fix"); append(" fix  ")
        appendInlineContent("none"); append(" no file · tap to pick file")
    }
    val content = mapOf(
        "linked" to FileLinkState.LINKED,
        "fix" to FileLinkState.FIX,
        "none" to FileLinkState.NO_FILE
    ).mapValues { (_, state) ->
        InlineTextContent(Placeholder(icon, icon, PlaceholderVerticalAlign.TextCenter)) {
            FileLinkIcon(state, 12.dp)
        }
    }
    Text(text, inlineContent = content, color = PocketTheme.colors.PhosphorMuted,
        fontFamily = Pocket6502FontFamily, fontSize = 10.sp, modifier = modifier)
}
