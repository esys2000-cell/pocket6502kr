@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502.disk.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.pocket6502.ui.theme.phosphorClickable
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import androidx.compose.ui.graphics.ImageBitmap

/** The IIgs card's coloured top edge. */
private val IIGS_EDGE = 3.dp

/** Background and text colour for a generated cover, worked out from the title. */
private fun coverColors(title: String): Pair<Color, Color> {
    var h = 0
    for (c in title.lowercase()) h = h * 31 + c.code
    val palette = Pocket6502Colors.CoverPalette
    return palette[Math.floorMod(h, palette.size)]
}

@Composable
fun GameCard(
    game: LibraryGame,
    /** "D1", "D2" or "HD" when one of its disks is in that drive. */
    inDrive: String?,
    /** The picture set with SET AS PICTURE, if the file exists. */
    picture: java.io.File? = null,
    /** When this card's picture last changed (GameLibrary.pictureStamp); a new value reloads it. */
    pictureStamp: Long = 0L,
    onClick: () -> Unit
) {
    val selected = inDrive != null
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pocket6502Colors.PanelRaised)
            .border(
                width = 1.dp,
                color = when {
                    selected -> Pocket6502Colors.Phosphor
                    !game.canStart -> Pocket6502Colors.BorderMuted
                    else -> Pocket6502Colors.Divider
                },
                shape = shape
            )
            .phosphorClickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.46f)) {
            Cover(game, picture, pictureStamp)
            // A IIgs game: an edge in the IIgs colour, over the picture so
            // every card stays the same height.
            if (game.isIIgs && game.canStart) Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(IIGS_EDGE)
                    .background(Pocket6502Colors.IIgsAccent)
            )
        }
        // Badges sit on a strip under the picture, not on it, so nothing
        // covers the game's title (usually at the top of the screen).
        // Always there and the same height, so every card lines up.
        BadgeStrip(CardBadges.lengths(game, inDrive), iigsRunnable = game.canStart)
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            val title = if (game.contains.size > 1) game.contains.joinToString(" · ") else game.title
            // Two lines; a name that doesn't fit scrolls once, then shows "…"
            // (DISK_BROWSER_DESIGN.md section 3). The disk in a drive keeps scrolling.
            Text(
                text = title,
                color = if (game.canStart) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                // Always two lines tall, so every card is the same height.
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // One info line, always there (empty if there's nothing to say):
            // the subtitle, else the IIgs note, else tags, else "5 of 8 disks".
            val info = when {
                game.subtitle != null -> game.subtitle
                !game.canStart -> "Needs an Apple IIgs"
                game.tags.isNotEmpty() -> game.tags.joinToString(" · ")
                game.missingDisks.isNotEmpty() -> "${game.presentDisks.size} of ${game.disks.size} disks"
                else -> ""
            }
            Text(
                text = info,
                color = Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                minLines = 1,
                maxLines = 1,
                overflow = if (game.subtitle != null) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .then(
                        // A long subtitle scrolls once; on the card in a drive it keeps scrolling.
                        if (game.subtitle != null) Modifier.basicMarquee(
                            iterations = if (selected) Int.MAX_VALUE else 1,
                            animationMode = MarqueeAnimationMode.Immediately
                        ) else Modifier
                    )
            )
        }
    }
}

@Composable
fun Cover(game: LibraryGame, picture: java.io.File?, pictureStamp: Long) {
    val bitmap by produceState<ImageBitmap?>(null, picture, pictureStamp) {
        value = picture?.let { file ->
            withContext(Dispatchers.IO) {
                if (file.exists()) runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull() else null
            }
        }
    }
    bitmap?.let { image ->
        Image(
            bitmap = image,
            contentDescription = "Picture of ${game.title}",
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.None,
            modifier = Modifier.fillMaxSize()
        )
        return
    }
    val name = if (game.contains.size > 1) game.contains.take(3).joinToString("\n") +
        (if (game.contains.size > 3) " …" else "") else game.title
    val (bg, fg) = coverColors(game.title)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (game.canStart) bg else Pocket6502Colors.IIgsCoverBg)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.uppercase(),
            color = if (game.canStart) fg else Pocket6502Colors.IIgsCoverText,
            fontFamily = Pocket6502FontFamily,
            fontSize = if (name.length > 24) 11.sp else 14.sp,
            lineHeight = if (name.length > 24) 13.sp else 17.sp,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A badge's text: measured by [BadgeStrip] with the same style it's drawn in. */
private val BadgeTextStyle = TextStyle(
    fontFamily = Pocket6502FontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 9.sp,
    lineHeight = 10.sp
)
private val BADGE_PADDING = 5.dp
private val BADGE_BORDER = 1.dp
private val BADGE_GAP = 4.dp
private val STRIP_PADDING = 5.dp
/** The badge strip's height: folder cards have an empty one, so every card lines up. */
private val STRIP_HEIGHT = 20.dp

/**
 * The strip under a card's picture: the drive and machine on the left, the
 * count on the right, at the longest of [lengths] that fits the card
 * ([CardBadges], [longestThatFits]).
 */
@Composable
private fun BadgeStrip(lengths: List<CardBadges>, iigsRunnable: Boolean) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(STRIP_HEIGHT)
            .background(Pocket6502Colors.CardBadgeStrip)
            .padding(horizontal = STRIP_PADDING),
        contentAlignment = Alignment.CenterStart
    ) {
        val room = constraints.maxWidth
        val badges = remember(lengths, room, density) {
            with(density) {
                // The border only draws (no size of its own): the padding is what's added.
                val chrome = 2 * BADGE_PADDING.roundToPx()
                val gap = BADGE_GAP.roundToPx()
                // Each badge, and a gap between each two (as the Row below lays them out).
                lengths.longestThatFits(room) { set ->
                    set.labels.sumOf { measurer.measure(it, BadgeTextStyle, maxLines = 1).size.width + chrome } +
                        gap * (set.labels.size - 1).coerceAtLeast(0)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Left: the drive and the machine, a gap apart.
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(BADGE_GAP)) {
                badges.drive?.let { Badge(it, Pocket6502Colors.Amber) }
                badges.machine?.let {
                    Badge(it, if (iigsRunnable) Pocket6502Colors.IIgsAccent else Pocket6502Colors.IIgsBadge)
                }
            }
            // Right: the count, at least a gap from them.
            badges.count?.let {
                if (badges.drive != null || badges.machine != null) Spacer(Modifier.width(BADGE_GAP))
                Badge(it, if (badges.countsPrograms) Pocket6502Colors.Amber else Pocket6502Colors.Phosphor)
            }
        }
    }
}

@Composable
private fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        style = BadgeTextStyle,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .border(BADGE_BORDER, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = BADGE_PADDING, vertical = 1.dp)
    )
}

/** A subfolder in the grid. */
@Composable
fun FolderCard(name: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pocket6502Colors.PanelRaised)
            .border(1.dp, Pocket6502Colors.Divider, shape)
            .combinedClickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.46f).background(Pocket6502Colors.FolderCardBg),
            contentAlignment = Alignment.Center
        ) {
            Text("📁", fontSize = 30.sp)
        }
        // Same empty badge strip as GameCard, so rows line up.
        Spacer(Modifier.fillMaxWidth().height(STRIP_HEIGHT).background(Pocket6502Colors.CardBadgeStrip))
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            // Same text block as GameCard (2-line title + 1 info line), so rows line up.
            Text(
                text = name,
                color = Pocket6502Colors.Amber,
                fontFamily = Pocket6502FontFamily,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Folder",
                color = Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
