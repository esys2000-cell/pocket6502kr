package com.rainbowdev.pocket.design.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.DriveActivity
import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.focusFrame
import com.rainbowdev.pocket.design.theme.phosphorClickable
import kotlin.math.roundToInt

/** Width of a toolbar menu row: label on the left, value on the right. */
private val MENU_WIDTH = 252.dp
private val MENU_ITEM_WIDTH = 220.dp
private val MENU_SECTION_TOP_PADDING = 7.dp
/** The space on each side of a separator's line. */
private val MENU_SEPARATOR_GAP = 4.dp
/**
 * The toolbar menus' text sizes, every menu's from here: a row's label (and
 * a disk's name), its value or detail, the counter on the tape deck, and a
 * section's heading or a note.
 */
private object MenuText {
    val LABEL = 11.sp
    val VALUE = 9.sp
    val COUNTER = 13.sp
    val SMALL = 8.sp
}
/**
 * A menu row's height. Material's 48 dp suits its 14 sp text; ours is
 * [MenuText.LABEL], so rows sit closer (chosen by eye on the phone), still
 * a fingertip's height.
 */
private val MENU_ROW_HEIGHT = 34.dp
/** The drive light next to D1 / D2 / HD. */
private val STATUS_DOT_SIZE = 7.dp
/** Smallest toolbar key: a comfortable thumb target. */
private val TOOLBAR_KEY_MIN_WIDTH = 44.dp

/**
 * One menu row: [label] on the left, [value] on the right. The label is never
 * shortened; a value too long for the space left scrolls sideways (like long
 * disk names elsewhere). [opensPage] adds a ">" that is always visible.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CommandMenuItem(
    label: String,
    value: String = "",
    enabled: Boolean = true,
    opensPage: Boolean = false,
    onClick: () -> Unit
) {
    val valueColor = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.width(MENU_ITEM_WIDTH),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = if (enabled) PocketTheme.colors.PhosphorBright else PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = MenuText.LABEL,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (value.isNotBlank()) {
                        Text(
                            text = value,
                            color = valueColor,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = MenuText.VALUE,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }
                }
                if (opensPage) {
                    Text(
                        text = ">",
                        color = valueColor,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = MenuText.VALUE,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.height(MENU_ROW_HEIGHT)
    )
}

/**
 * A disk in the quick swap menu. The whole name is shown: a long one scrolls
 * sideways, since disks of one game often differ only at the end.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickSwapDiskItem(name: String, inDrive: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.width(MENU_WIDTH),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    color = if (inDrive) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = MenuText.LABEL,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
                if (inDrive) {
                    Text(
                        text = "IN DRIVE",
                        color = PocketTheme.colors.PhosphorMuted,
                        fontFamily = PocketTheme.fontFamily,
                        fontSize = MenuText.VALUE,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        onClick = onClick,
        modifier = Modifier.height(MENU_ROW_HEIGHT)
    )
}

/**
 * A tape deck's keys in one menu row: PLAY, STOP, REWIND and FORWARD as the
 * deck's own keys, the one down pushed in as a latched key is, and the
 * deck's counter at the end, which a tap zeroes, as the deck's own button
 * did. Nothing here closes the menu.
 */
@Composable
fun TapeDeckRow(now: TapeDeckNow, onKey: (TapeKey) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .width(MENU_WIDTH)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (key in TapeKey.LATCHING) {
            DeckKey(key, down = now.motion.key == key) { onKey(key) }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = now.counterShown,
            color = PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = MenuText.COUNTER,
            modifier = Modifier
                .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(4.dp))
                .clickable { onKey(TapeKey.RESET_COUNTER) }
                .semantics {
                    contentDescription = "Counter ${now.counterShown}: ${TapeKey.RESET_COUNTER.label}"
                    role = Role.Button
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * One of the deck's keys, drawn as a block with a side: up, its face stands
 * high with the side below it; [down], the face is pushed into the deck,
 * darker, its side almost gone, as a latched key sits until STOP lifts it.
 */
@Composable
private fun DeckKey(key: TapeKey, down: Boolean, onPress: () -> Unit) {
    val travel = if (down) DECK_KEY_TRAVEL else 0.dp
    Box(
        modifier = Modifier
            .size(DECK_KEY_WIDTH, DECK_KEY_HEIGHT)
            .background(PocketTheme.colors.DarkPanelDeep, RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onPress)
            .semantics {
                contentDescription = if (down) "${key.label}, down" else key.label
                role = Role.Button
            }
    ) {
        Box(
            modifier = Modifier
                .padding(top = travel)
                .size(DECK_KEY_WIDTH, DECK_KEY_HEIGHT - DECK_KEY_SIDE)
                .background(if (down) PocketTheme.colors.DarkPanel else PocketTheme.colors.ButtonActive, RoundedCornerShape(4.dp))
                .border(1.dp, if (down) PocketTheme.colors.BorderMuted else PocketTheme.colors.PhosphorMuted, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = DeckIcons.BY_KEY.getValue(key),
                contentDescription = null,
                tint = if (down) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorBright,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private val DECK_KEY_WIDTH = 38.dp
private val DECK_KEY_HEIGHT = 32.dp
/** How much of a key's side shows below its face while it's up. */
private val DECK_KEY_SIDE = 6.dp
/** How far a key down sits pushed in: all but a sliver of its side. */
private val DECK_KEY_TRAVEL = 5.dp

/**
 * A line, then [label] as the title of the items under it (SYS → MODEL's
 * makers, a drive's name). For a line alone between groups, use
 * [CommandMenuSeparator].
 */
@Composable
fun CommandMenuSectionHeader(label: String) {
    Column(modifier = Modifier.width(MENU_WIDTH)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(PocketTheme.colors.Divider)
        )
        Text(
            text = label,
            color = PocketTheme.colors.PhosphorMuted,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = MenuText.SMALL,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = MENU_SECTION_TOP_PADDING,
                bottom = 2.dp
            )
        )
    }
}

/** A line between groups of a menu's items, with as much space above it as below. */
@Composable
fun CommandMenuSeparator() {
    Box(
        modifier = Modifier
            .width(MENU_WIDTH)
            .padding(vertical = MENU_SEPARATOR_GAP)
            .height(1.dp)
            .background(PocketTheme.colors.Divider)
    )
}

@Composable
fun CommandMenuSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange = 0..100,
    unit: String = "%",
    enabled: Boolean = true,
    /** Called once when the finger lets go of the slider. */
    onValueChangeFinished: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .width(MENU_WIDTH)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (enabled) PocketTheme.colors.PhosphorBright else PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = MenuText.LABEL,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (unit == "%") "$value%" else "$value $unit",
                color = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
                fontSize = MenuText.VALUE
            )
        }
        PocketSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** A small dim note under a menu setting. */
@Composable
fun CommandMenuNote(text: String) {
    Text(
        text = text,
        color = PocketTheme.colors.PhosphorMuted,
        fontFamily = PocketTheme.fontFamily,
        fontSize = MenuText.SMALL,
        modifier = Modifier
            .width(MENU_WIDTH)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

/**
 * The drive pill's text: "T17", "T17 R", and with a 3.5" drive's [side]
 * "T43·1 R". [mode] is the active drive's R / W / WP / S / - (or ""). No
 * track when its engine doesn't say where the head is: just the mode.
 */
internal fun drivePillText(track: Int?, side: Int?, mode: String): String = buildString {
    if (track != null) {
        append('T')
        append(track.coerceIn(0, 99).toString().padStart(2, '0'))
        if (side != null) {
            append('·')
            append(side)
        }
    }
    if (mode.isNotEmpty()) {
        if (isNotEmpty()) append(' ')
        append(mode)
    }
}

@Composable
fun DiskActivityChip(
    activity: DriveActivity,
    /** The drives with a light, in order. */
    lights: List<MediaSlot>,
    onDriveTap: ((drive: SlotId) -> Unit)? = null
) {
    val colors = PocketTheme.colors
    fun ledColor(status: DriveStatus): Color = when (status) {
        DriveStatus.READING -> colors.Phosphor
        DriveStatus.WRITING -> colors.Error
        DriveStatus.OFF -> colors.Divider
    }

    fun modeGlyph(status: DriveStatus): String = when (status) {
        DriveStatus.READING -> "R"
        DriveStatus.WRITING -> "W"
        DriveStatus.OFF -> ""
    }

    val mode = modeGlyph(activity.activeStatus)

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .border(0.5.dp, colors.Divider, RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        lights.forEach { slot ->
            val light = activity.of(slot.id)
            DriveLight(
                label = slot.label,
                color = ledColor(light.status),
                writeProtected = light.writeProtected,
                onTap = onDriveTap?.let { tap -> { tap(slot.id) } }
            )
        }
        Text(
            text = drivePillText(activity.track, activity.side, mode),
            color = if (mode.isNotEmpty()) {
                colors.Phosphor
            } else {
                colors.PhosphorMuted
            },
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp)
        )
    }
}

/**
 * "D1 ● ▾": tapping it opens the quick swap menu. Write-protected: the whole
 * block turns silver, its text dark, and the light gets a dark rim so its
 * activity colour still stands out.
 */
@Composable
private fun DriveLight(label: String, color: Color, writeProtected: Boolean, onTap: (() -> Unit)?) {
    val textColor = if (writeProtected) PocketTheme.colors.Background else PocketTheme.colors.PhosphorMuted
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .then(
                if (onTap != null) {
                    Modifier
                        .phosphorClickable(onClick = onTap)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (writeProtected) {
                                "$label, write-protected: change what's in it"
                            } else {
                                "$label: change what's in it"
                            }
                        }
                } else Modifier
            )
            .then(
                if (writeProtected) {
                    Modifier
                        .padding(vertical = 3.dp)
                        .background(PocketTheme.colors.Silver, RoundedCornerShape(4.dp))
                } else Modifier
            )
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        // Always the rim's size, so turning WP on doesn't change the pill's width.
        Box(
            modifier = Modifier
                .size(STATUS_DOT_SIZE + 2.dp)
                .then(
                    if (writeProtected) Modifier.background(PocketTheme.colors.Background, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(STATUS_DOT_SIZE)
                    .background(color, CircleShape)
            )
        }
        if (onTap != null) {
            Text(
                text = "▾",
                color = if (writeProtected) PocketTheme.colors.Background else PocketTheme.colors.Phosphor,
                fontSize = 9.sp
            )
        }
    }
}

/**
 * A toolbar badge for something not normal that shouldn't go unnoticed: the
 * speed ("2X", left on from an earlier session or restored by a save state)
 * or a captured mouse ("MOUSE"). Display only.
 */
@Composable
fun ToolbarBadge(label: String, contentDescription: String) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .background(PocketTheme.colors.Amber, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = PocketTheme.colors.Background,
            fontFamily = PocketTheme.fontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun ToolbarCommandButton(
    label: String,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    ToolbarButtonFrame(contentDescription, active, onClick) { lit ->
        Text(
            text = label,
            color = if (lit) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

/** A toolbar button showing the keyboard icon; lit while [active]. */
@Composable
fun ToolbarKeyboardButton(
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    ToolbarButtonFrame(contentDescription, active, onClick) { lit ->
        KeyboardIcon(
            color = if (lit) PocketTheme.colors.PhosphorBright else PocketTheme.colors.Phosphor,
            width = 22.dp
        )
    }
}

/** The look every toolbar button shares: lit (glow, bright border) while active or pressed. */
@Composable
private fun ToolbarButtonFrame(
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    content: @Composable (lit: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(6.dp)
    val lit = active || pressed
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = TOOLBAR_KEY_MIN_WIDTH)
            .shadow(if (lit) 6.dp else 0.dp, shape)
            .clip(shape)
            .background(
                if (lit) PocketTheme.colors.ActiveFill
                else PocketTheme.colors.Panel
            )
            .border(
                width = if (lit) 1.dp else 0.5.dp,
                color = if (lit) PocketTheme.colors.Phosphor else PocketTheme.colors.Divider,
                shape = shape
            )
            .focusFrame(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        content(lit)
    }
}
