@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketColors
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Background and text colour for a generated cover, one of [palette]'s, worked out from the title. */
private fun coverColors(title: String, palette: List<Pair<Color, Color>>): Pair<Color, Color> {
    var h = 0
    for (c in title.lowercase()) h = h * 31 + c.code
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
    /** Its part in the grid's selection; null when cards can't be selected (choosing a disk). */
    selection: TileSelection? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val inADrive = inDrive != null
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PocketTheme.colors.PanelRaised)
            .tileBorder(PocketTheme.colors, selection, shape, inDrive = inADrive)
            .tileClicks(selection, onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1.46f)) {
            Cover(game, picture, pictureStamp)
            MachineTab(game.group?.tag ?: UNKNOWN, Modifier.align(Alignment.TopStart))
            if (selection?.selected == true) SelectedTick(Modifier.align(Alignment.TopEnd))
        }
        // Badges sit on a strip under the picture, not on it, so only the
        // small machine tab covers the game's title (usually at the top of the screen).
        // Always there and the same height, so every card lines up.
        BadgeStrip(CardBadges.lengths(game, inDrive))
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            val title = if (game.contains.size > 1) game.contains.joinToString(" · ") else game.title
            // Two lines; a name that doesn't fit scrolls once, then shows "…"
            // (DISK_BROWSER_DESIGN.md section 3). The disk in a drive keeps scrolling.
            Text(
                text = title,
                color = PocketTheme.colors.Phosphor,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                // Always two lines tall, so every card is the same height.
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // One info line, always there (empty if there's nothing to say):
            // the subtitle, else tags, else "5 of 8 files".
            val info = when {
                game.subtitle != null -> game.subtitle
                game.tags.isNotEmpty() -> game.tags.joinToString(" · ")
                game.missingDisks.isNotEmpty() -> "${game.presentDisks.size} of ${game.disks.size} files"
                else -> ""
            }
            Text(
                text = info,
                color = PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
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
                            iterations = if (inADrive) Int.MAX_VALUE else 1,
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
    val (bg, fg) = coverColors(game.title, PocketTheme.colors.CoverPalette)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.uppercase(),
            color = fg,
            fontFamily = PocketTheme.fontFamily,
            fontSize = if (name.length > 24) 11.sp else 14.sp,
            lineHeight = if (name.length > 24) 13.sp else 17.sp,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A badge's text in [font]: measured by [BadgeStrip] with the same style it's drawn in. */
private fun badgeTextStyle(font: FontFamily) = TextStyle(
    fontFamily = font,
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
 * The strip under a card's picture: the drive on the left, the count on
 * the right, at the longest of [lengths] that fits the card
 * ([CardBadges], [longestThatFits]).
 */
@Composable
private fun BadgeStrip(lengths: List<CardBadges>) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = badgeTextStyle(PocketTheme.fontFamily)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(STRIP_HEIGHT)
            .background(PocketTheme.colors.CardBadgeStrip)
            .padding(horizontal = STRIP_PADDING),
        contentAlignment = Alignment.CenterStart
    ) {
        val room = constraints.maxWidth
        val badges = remember(lengths, room, density, style) {
            with(density) {
                // The border only draws (no size of its own): the padding is what's added.
                val chrome = 2 * BADGE_PADDING.roundToPx()
                val gap = BADGE_GAP.roundToPx()
                // Each badge, and a gap between each two (as the Row below lays them out).
                lengths.longestThatFits(room) { set ->
                    set.labels.sumOf { measurer.measure(it, style, maxLines = 1).size.width + chrome } +
                        gap * (set.labels.size - 1).coerceAtLeast(0)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Left: the drive.
            Row(Modifier.weight(1f)) {
                badges.drive?.let { Badge(it, PocketTheme.colors.Amber) }
            }
            // Right: the count, at least a gap from it.
            badges.count?.let {
                if (badges.drive != null) Spacer(Modifier.width(BADGE_GAP))
                Badge(it, if (badges.countsPrograms) PocketTheme.colors.Amber else PocketTheme.colors.Phosphor)
            }
        }
    }
}

/**
 * The machine BOOT starts the game on ([com.rainbowdev.pocket.core.ModelGroup.tag]),
 * in the picture's top left corner: on every card, so none has to be told
 * apart by what's missing.
 */
@Composable
private fun MachineTab(tag: String, modifier: Modifier = Modifier) {
    Text(
        text = tag,
        color = PocketTheme.colors.Background,
        style = badgeTextStyle(PocketTheme.fontFamily),
        maxLines = 1,
        modifier = modifier
            .background(PocketTheme.colors.MachineTab, RoundedCornerShape(bottomEnd = 4.dp))
            .padding(horizontal = BADGE_PADDING, vertical = 1.dp)
    )
}

@Composable
private fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        style = badgeTextStyle(PocketTheme.fontFamily),
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .border(BADGE_BORDER, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = BADGE_PADDING, vertical = 1.dp)
    )
}

/**
 * A card's or folder tile's part in the grid's selection: whether it's
 * [selected], whether [anySelected] tile is, and [onHold], what a long
 * press does (select it, or take it out). While [anySelected], a tap does
 * [onHold] too ([tileClicks]).
 */
class TileSelection(val selected: Boolean, val anySelected: Boolean, val onHold: () -> Unit)

/** A selected tile's bright border; else a card in a drive's, else the plain one. */
private fun Modifier.tileBorder(colors: PocketColors, selection: TileSelection?, shape: RoundedCornerShape, inDrive: Boolean = false): Modifier =
    when {
        selection?.selected == true -> border(2.dp, colors.PhosphorBright, shape)
        inDrive -> border(1.dp, colors.Phosphor, shape)
        else -> border(1.dp, colors.Divider, shape)
    }

/** A tap opens the tile, or, while anything is selected, selects it or takes it out; a long press does that too. */
private fun Modifier.tileClicks(selection: TileSelection?, onOpen: () -> Unit): Modifier =
    semantics { selected = selection?.selected == true }.phosphorClickable(
        onLongClick = selection?.onHold,
        onLongClickLabel = selection?.let { if (it.selected) "Deselect" else "Select" }
    ) {
        if (selection != null && selection.anySelected) selection.onHold() else onOpen()
    }

/** The ✓ in a selected tile's corner. */
@Composable
private fun SelectedTick(modifier: Modifier) {
    Text(
        "✓",
        color = PocketTheme.colors.Background,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = modifier.padding(4.dp).background(PocketTheme.colors.PhosphorBright, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp)
    )
}

/** A subfolder in the grid. [selection]: its part in the grid's selection; null for "..", which can't be selected. */
@Composable
fun FolderCard(name: String, selection: TileSelection? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PocketTheme.colors.PanelRaised)
            .tileBorder(PocketTheme.colors, selection, shape)
            .tileClicks(selection, onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.46f).background(PocketTheme.colors.FolderCardBg),
            contentAlignment = Alignment.Center
        ) {
            Text("📁", fontSize = 30.sp)
            if (selection?.selected == true) SelectedTick(Modifier.align(Alignment.TopEnd))
        }
        // Same empty badge strip as GameCard, so rows line up.
        Spacer(Modifier.fillMaxWidth().height(STRIP_HEIGHT).background(PocketTheme.colors.CardBadgeStrip))
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)) {
            // Same text block as GameCard (2-line title + 1 info line), so rows line up.
            Text(
                text = name,
                color = PocketTheme.colors.Amber,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Folder",
                color = PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
