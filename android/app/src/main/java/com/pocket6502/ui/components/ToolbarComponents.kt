package com.pocket6502.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import kotlin.math.roundToInt
import com.pocket6502.core.DiskActivityUi
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.input.KeyDef
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily

/** Width of a toolbar menu row: label on the left, value on the right. */
private val MENU_ITEM_WIDTH = 220.dp
private val MENU_SECTION_TOP_PADDING = 7.dp
/** The drive light next to D1 / D2 / HD. */
private val STATUS_DOT_SIZE = 7.dp
/** Smallest toolbar key: a comfortable thumb target. */
private val TOOLBAR_KEY_MIN_WIDTH = 44.dp
/** Height of a key on the quick-key row. */
private val KEY_ROW_HEIGHT = 56.dp

internal object DiskStatusCodes {
    const val OFF = 0
    const val READ = 1
    const val WRITE = 2
    const val PROT = 3
    const val EMPTY = 4
    const val SPIN = 5
}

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
    indent: Boolean = false,
    opensPage: Boolean = false,
    onClick: () -> Unit
) {
    val valueColor = if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorMuted
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.width(MENU_ITEM_WIDTH),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    color = if (enabled) Pocket6502Colors.PhosphorBright else Pocket6502Colors.PhosphorMuted,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = if (indent) 12.dp else 0.dp)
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
                            fontFamily = Pocket6502FontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                        )
                    }
                }
                if (opensPage) {
                    Text(
                        text = ">",
                        color = valueColor,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        enabled = enabled,
        onClick = onClick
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
                modifier = Modifier.width(Pocket6502Constants.MENU_WIDTH),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    color = if (inDrive) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
                if (inDrive) {
                    Text(
                        text = "IN DRIVE",
                        color = Pocket6502Colors.PhosphorMuted,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        onClick = onClick
    )
}

@Composable
fun CommandMenuSectionHeader(label: String) {
    Column(modifier = Modifier.width(Pocket6502Constants.MENU_WIDTH)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Pocket6502Colors.Divider)
        )
        Text(
            text = label,
            color = Pocket6502Colors.PhosphorMuted,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = MENU_SECTION_TOP_PADDING,
                bottom = 2.dp
            )
        )
    }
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
            .width(Pocket6502Constants.MENU_WIDTH)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (enabled) Pocket6502Colors.PhosphorBright else Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (unit == "%") "$value%" else "$value $unit",
                color = if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorMuted,
                fontFamily = Pocket6502FontFamily,
                fontSize = 11.sp
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Pocket6502Colors.PhosphorBright,
                activeTrackColor = Pocket6502Colors.Phosphor,
                inactiveTrackColor = Pocket6502Colors.Divider,
                disabledThumbColor = Pocket6502Colors.PhosphorMuted,
                disabledActiveTrackColor = Pocket6502Colors.PhosphorMuted,
                disabledInactiveTrackColor = Pocket6502Colors.Divider
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** A small dim note under a menu setting. */
@Composable
fun CommandMenuNote(text: String) {
    Text(
        text = text,
        color = Pocket6502Colors.PhosphorMuted,
        fontFamily = Pocket6502FontFamily,
        fontSize = 10.sp,
        modifier = Modifier
            .width(Pocket6502Constants.MENU_WIDTH)
            .padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

@Composable
internal fun DiskActivityChip(
    activity: DiskActivityUi,
    onDriveTap: ((drive: Int) -> Unit)? = null
) {
    fun ledColor(status: Int): Color = when (status) {
        DiskStatusCodes.READ -> Pocket6502Colors.Phosphor
        DiskStatusCodes.WRITE -> Pocket6502Colors.Error
        DiskStatusCodes.PROT -> Pocket6502Colors.Amber
        DiskStatusCodes.SPIN -> Pocket6502Colors.PhosphorMuted
        else -> Pocket6502Colors.Divider
    }

    fun modeGlyph(status: Int): String = when (status) {
        DiskStatusCodes.READ -> "R"
        DiskStatusCodes.WRITE -> "W"
        DiskStatusCodes.PROT -> "WP"
        DiskStatusCodes.SPIN -> "S"
        DiskStatusCodes.EMPTY -> "-"
        else -> ""
    }

    val activeStatus = if (activity.activeDrive == 1) {
        activity.drive1Status
    } else {
        activity.drive2Status
    }
    val mode = modeGlyph(activeStatus)

    Row(
        modifier = Modifier
            .fillMaxHeight()
            .border(0.5.dp, Pocket6502Colors.Divider, RoundedCornerShape(6.dp))
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        DriveLight(
            label = "D1",
            color = ledColor(activity.drive1Status),
            onTap = onDriveTap?.let { tap -> { tap(1) } }
        )
        DriveLight(
            label = "D2",
            color = ledColor(activity.drive2Status),
            onTap = onDriveTap?.let { tap -> { tap(2) } }
        )
        Text(
            text = buildString {
                append('T')
                append(activity.track.coerceIn(0, 99).toString().padStart(2, '0'))
                if (mode.isNotEmpty()) {
                    append(' ')
                    append(mode)
                }
            },
            color = if (mode.isNotEmpty()) {
                Pocket6502Colors.Phosphor
            } else {
                Pocket6502Colors.PhosphorMuted
            },
            fontFamily = Pocket6502FontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp)
        )
    }
}

/** "D1 ● ▾": tapping it opens the quick swap menu for that drive. */
@Composable
private fun DriveLight(label: String, color: Color, onTap: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .then(
                if (onTap != null) {
                    Modifier
                        .clickable(onClick = onTap)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Drive $label: swap disk"
                        }
                } else Modifier
            )
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = Pocket6502Colors.PhosphorMuted,
            fontFamily = Pocket6502FontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .size(STATUS_DOT_SIZE)
                .background(color, CircleShape)
        )
        if (onTap != null) {
            Text(
                text = "▾",
                color = Pocket6502Colors.Phosphor,
                fontSize = 9.sp
            )
        }
    }
}

/**
 * Shows the speed, e.g. "2X", when it isn't normal, so a speed left on from
 * an earlier session or restored by a save state doesn't go unnoticed.
 * Display only.
 */
@Composable
internal fun SpeedBadge(label: String) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .background(Pocket6502Colors.Amber, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp)
            .semantics { contentDescription = "Speed $label" },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Pocket6502Colors.Background,
            fontFamily = Pocket6502FontFamily,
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
                if (lit) Pocket6502Colors.ActiveFill
                else Pocket6502Colors.Panel
            )
            .border(
                width = if (lit) 1.dp else 0.5.dp,
                color = if (lit) Pocket6502Colors.Phosphor else Pocket6502Colors.Divider,
                shape = shape
            )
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
        Text(
            text = label,
            color = if (lit) Pocket6502Colors.PhosphorBright else Pocket6502Colors.Phosphor,
            fontFamily = Pocket6502FontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
fun KeyStrip(
    rows: List<List<KeyDef>>,
    onKeyPress: (KeyDef) -> Unit,
    activeKeys: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val repetitions = 100
    val totalItems = rows.size * repetitions
    val middleStart = (repetitions / 2) * rows.size
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = middleStart)

    Box(modifier = modifier.fillMaxHeight()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(Pocket6502Colors.PanelRaised)
                .padding(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(totalItems) { index ->
                val row = rows[index % rows.size]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    row.forEach { keyDef ->
                        KeyButton(
                            keyDef = keyDef,
                            active = keyDef.action in activeKeys,
                            onClick = { onKeyPress(keyDef) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .align(Alignment.Center)
                .background(Pocket6502Colors.DiskActivity)
        )
    }
}

@Composable
fun KeyButton(
    keyDef: KeyDef,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (keyDef.action == "NONE") {
        Spacer(
            modifier = modifier
                .height(KEY_ROW_HEIGHT)
                .clip(RoundedCornerShape(8.dp))
                .background(Pocket6502Colors.Background)
                .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val background = when {
        isPressed || active -> Pocket6502Colors.ActiveFill
        else -> Pocket6502Colors.Panel
    }

    Column(
        modifier = modifier
            .height(KEY_ROW_HEIGHT)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(
                if (isPressed || active) 2.dp else 1.dp,
                if (isPressed || active) {
                    Pocket6502Colors.Phosphor
                } else {
                    Pocket6502Colors.PhosphorDim
                },
                RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = keyDef.text,
            color = if (isPressed || active) {
                Pocket6502Colors.PhosphorBright
            } else {
                Pocket6502Colors.Phosphor
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = Pocket6502FontFamily
        )
        if (keyDef.label.isNotEmpty()) {
            Text(
                text = keyDef.label,
                color = Pocket6502Colors.PhosphorMuted,
                fontSize = 9.sp,
                fontFamily = Pocket6502FontFamily
            )
        }
    }
}
