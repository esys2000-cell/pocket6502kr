package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.FileSize
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.ButtonRow
import com.rainbowdev.pocket.design.theme.focusStop
import com.rainbowdev.pocket.design.components.screenEntry
import com.rainbowdev.pocket.design.components.switchesPanes
import com.rainbowdev.pocket.design.components.rememberFocusPanes
import com.rainbowdev.pocket.design.components.remembersFocus
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.lerp
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.design.LocalAppConfig
import com.rainbowdev.pocket.design.components.blockTouchesBehind
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

@OptIn(ExperimentalLayoutApi::class) // FlowRow for a system's models
@Composable
fun RomSetupOverlay(
    /** The models SYS → MODEL offers, in its order. */
    models: List<MachineModel>,
    catalog: RomCatalog,
    statuses: List<RomStatus>,
    bundledRomsAvailable: Boolean,
    folderLabel: String?,
    /** A check or a GET is under way: the buttons wait. */
    busy: Boolean,
    /** The ROM folder is being read: the panel says so. */
    checking: Boolean,
    message: String?,
    canClose: Boolean,
    /** A missing file that says where it's from can be fetched (GET); otherwise its row says where to get it. */
    canGet: Boolean,
    /** The file GET is fetching: its row shows how far it's come. */
    fetching: RomFetching?,
    /** What [message] says a start lacks: the list scrolls to them and pulses them. */
    missing: List<String>,
    onGet: (RomSpec) -> Unit,
    onSelectFolder: () -> Unit,
    onRescan: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val helpUrl = LocalAppConfig.current.helpSection("system", "roms")
    fun modelIsReady(model: MachineModel): Boolean =
        catalog.readyFor(model, statuses, bundledRomsAvailable)
    fun isBuiltIn(status: RomStatus): Boolean = bundledRomsAvailable && status.spec.bundled
    fun isUsable(status: RomStatus): Boolean = status.usable(bundledRomsAvailable)
    val sections = romSections(models.map { it.group }.distinct(), statuses)
    val inScreenOrder = sections.flatMap { section -> section.kinds.flatMap { it.statuses } }
    // The "why it's red" hint: the first ROM, in screen order, that can't be used.
    val firstUnusable = inScreenOrder.firstOrNull { !isUsable(it) }?.spec?.canonicalName
    val firstChoice = inScreenOrder.firstOrNull { it.spec.choice != null }?.spec?.canonicalName
    // A controller: the panel and the list are panes (◀ ▶ between them, each back where it was); the
    // panel's buttons a row; each ROM a stop to read, its GET beside it with ▶.
    val panes = rememberFocusPanes(listOf(RomPane.PANEL, RomPane.LIST))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PocketTheme.colors.Background)
            .blockTouchesBehind()
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().switchesPanes(panes) { listOf(RomPane.PANEL, RomPane.LIST) },
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            panes.Pane(RomPane.PANEL) {
                // The buttons stay at the panel's foot, in one row; what's above them scrolls when a message is long.
                // Each model's readiness is under its system's heading in the list, so no number of models crowds this panel.
                Column(
                    modifier = panes.modifier(RomPane.PANEL)
                        .width(250.dp)
                        .fillMaxHeight()
                        .background(PocketTheme.colors.Panel, RoundedCornerShape(8.dp))
                        .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(8.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "ROM SETUP",
                                color = PocketTheme.colors.Phosphor,
                                fontFamily = PocketTheme.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "HELP \u203A",
                                color = PocketTheme.colors.PhosphorBright,
                                fontFamily = PocketTheme.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .hintTarget(HintTarget.ROM_HELP_LINK)
                                    .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(4.dp))
                                    .border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(4.dp))
                                    .remembersFocus("help")
                                    .phosphorClickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(helpUrl))
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            if (bundledRomsAvailable) {
                                "Bundled ROMs are the default. Valid imported files override them."
                            } else {
                                "Select a folder containing ROM files you are entitled to use."
                            },
                            color = PocketTheme.colors.PhosphorMuted,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 11.sp
                        )
                        Text(
                            folderLabel ?: "No ROM folder selected",
                            color = if (folderLabel == null) {
                                PocketTheme.colors.RomErrorDark
                            } else {
                                PocketTheme.colors.PhosphorBright
                            },
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (checking) CheckingFolder()
                        message?.let {
                            Text(
                                it,
                                color = PocketTheme.colors.RomWarning,
                                fontFamily = PocketTheme.fontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }
                    ButtonRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        RomSetupButton(
                            label = if (folderLabel == null) "SELECT FOLDER" else "CHANGE FOLDER",
                            enabled = !busy,
                            onClick = onSelectFolder,
                            // A controller opens the screen here, on what it's for (HoldsFocus).
                            modifier = Modifier
                                .screenEntry()
                                .remembersFocus("folder")
                                
                                .weight(1f)
                                .hintTarget(
                                    HintTarget.ROM_SELECT_FOLDER,
                                    enabled = folderLabel == null && !bundledRomsAvailable
                                )
                        )
                        RomSetupButton(
                            "RESCAN", folderLabel != null && !busy, onRescan,
                            modifier = Modifier.remembersFocus("rescan")
                                .hintTarget(HintTarget.ROM_RESCAN_BUTTON, enabled = folderLabel != null)
                        )
                        if (canClose) {
                            RomSetupButton("CLOSE", !busy, onClose, Modifier.remembersFocus("close"))
                        }
                    }
                }
            }

            // A start's missing ROMs: scrolled to, then pulsed slowly for a few seconds so the eye finds them.
            val listItems = romListItems(sections)
            val listState = rememberLazyListState()
            val pulse = remember { Animatable(0f) }
            LaunchedEffect(missing) {
                val first = listItems.firstRowOf(missing) ?: return@LaunchedEffect
                listState.animateScrollToItem(first)
                repeat(PULSES) {
                    pulse.animateTo(1f, tween(PULSE_MS))
                    pulse.animateTo(0f, tween(PULSE_MS))
                }
            }
            panes.Pane(RomPane.LIST) {
                LazyColumn(
                    state = listState,
                    modifier = panes.modifier(RomPane.LIST)
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(listItems, key = { it.key }) { item ->
                        when (item) {
                            is RomListItem.Heading -> Text(
                                item.group.title,
                                color = PocketTheme.colors.PhosphorBright,
                                fontFamily = PocketTheme.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            is RomListItem.Models -> FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                models.filter { it.group == item.group }.forEach { ModelTag(it.label, modelIsReady(it)) }
                            }
                            is RomListItem.Kind -> Text(
                                item.kind.section,
                                color = PocketTheme.colors.PhosphorMuted,
                                fontFamily = PocketTheme.fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                            )
                            is RomListItem.Row -> {
                                val status = item.status
                                RomRow(
                                    status,
                                    source = when {
                                        status.state == RomValidationState.VALID -> "PRESENT"
                                        isBuiltIn(status) -> "BUNDLED"
                                        else -> status.standingIn ?: status.state.displayLabel()
                                    },
                                    usable = isUsable(status),
                                    unusableHint = status.spec.canonicalName == firstUnusable,
                                    choiceHint = status.spec.canonicalName == firstChoice,
                                    fetch = status.spec.download?.takeIf { status.state != RomValidationState.VALID }?.let { download ->
                                        when {
                                            fetching?.name == status.spec.canonicalName -> RomFetch.Coming(fetching.progress)
                                            canGet && !busy -> RomFetch.Get { onGet(status.spec) }
                                            canGet -> null
                                            else -> RomFetch.From(download.site)
                                        }
                                    },
                                    pulse = if (status.spec.canonicalName in missing) pulse.value else 0f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** ROM SETUP's two panes, for a controller's ◀ ▶. */
private enum class RomPane { PANEL, LIST }

/**
 * One ROM: its name, size and use, and where it comes from ([source]); red
 * when it can't be [usable]. The hints about an unusable ROM and a choice
 * of ROMs point at the row with [unusableHint] and [choiceHint].
 */
/** What a row offers for a missing file that says where it's from: GET, how far its download has come, or the site to get it from. */
private sealed interface RomFetch {
    data class Get(val onGet: () -> Unit) : RomFetch
    data class Coming(val progress: RomDownloadProgress) : RomFetch
    data class From(val site: String) : RomFetch
}

@Composable
private fun RomRow(
    status: RomStatus,
    source: String,
    usable: Boolean,
    unusableHint: Boolean,
    choiceHint: Boolean,
    fetch: RomFetch? = null,
    /** 0 to 1: how lit its pulse is, when it's one a start lacks. */
    pulse: Float = 0f
) {
    // A controller rests on the row to read it (a stop), its GET beside it with ▶ (FocusRow).
    val row = remember { FocusRow() }
    Row(
        modifier = Modifier
            .focusRow(row)
            .fillMaxWidth()
            .hintTarget(HintTarget.ROM_UNUSABLE_ROW, enabled = unusableHint)
            .hintTarget(HintTarget.ROM_CHOICE_ROW, enabled = choiceHint)
            .background(lerp(PocketTheme.colors.Panel, PocketTheme.colors.PanelRaised, pulse), RoundedCornerShape(5.dp))
            .border(
                1.dp,
                lerp(if (!usable) PocketTheme.colors.RomErrorDeep else PocketTheme.colors.Divider, PocketTheme.colors.PhosphorBright, pulse),
                RoundedCornerShape(5.dp)
            )
            .remembersFocus("rom ${status.spec.canonicalName}")
            .rowItem(row)
            .focusStop()
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                status.spec.canonicalName,
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Text(
                "${status.describedBy()} · ${status.spec.usage}",
                color = PocketTheme.colors.PhosphorMuted,
                fontFamily = PocketTheme.fontFamily,
                fontSize = 9.sp
            )
            if (fetch is RomFetch.From) {
                Text(
                    "FREE FROM ${fetch.site.uppercase()}",
                    color = PocketTheme.colors.PhosphorMuted,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 9.sp
                )
            }
        }
        if (fetch is RomFetch.Coming) {
            DownloadBar(fetch.progress, Modifier.padding(end = 10.dp))
        }
        if (fetch is RomFetch.Get) {
            Text(
                "GET",
                color = PocketTheme.colors.PhosphorBright,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(4.dp))
                    .border(1.dp, PocketTheme.colors.Phosphor, RoundedCornerShape(4.dp))
                    .rowItem(row)
                    .phosphorClickable(onClick = fetch.onGet)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Text(
            source,
            color = if (usable) PocketTheme.colors.Phosphor else PocketTheme.colors.RomError,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        )
    }
}

/** Says the ROM folder is being read, the words breathing slowly so a long check doesn't look stuck. */
@Composable
private fun CheckingFolder() {
    val breathing by rememberInfiniteTransition(label = "checking").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(CHECKING_BREATH_MS), RepeatMode.Reverse),
        label = "checkingAlpha"
    )
    Text(
        "Checking your ROM folder\u2026",
        color = PocketTheme.colors.PhosphorBright,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        modifier = Modifier.alpha(breathing)
    )
}

/**
 * A download's progress, as the online libraries' rows show theirs: the
 * bar fills with how much has come in, and says the percent, or the size
 * so far when the site gave none.
 */
@Composable
private fun DownloadBar(progress: RomDownloadProgress, modifier: Modifier = Modifier) {
    val colors = PocketTheme.colors
    val fraction = progress.fraction
    Box(
        modifier = modifier
            .width(76.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, colors.Divider, RoundedCornerShape(4.dp))
            .drawBehind {
                drawRect(colors.PanelRaised)
                if (fraction != null) drawRect(colors.OnlineProgress, size = Size(size.width * fraction, size.height))
            }
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            fraction?.let { "${(it * 100).toInt()}%" } ?: FileSize.text(progress.bytes),
            color = colors.PhosphorBright,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

/**
 * What a row says of its ROM's file: an image's size (the first, the
 * ROM's own); for a file found by its contents, which one is there
 * ("WHDLOAD 20.1") or why it isn't the file, else any version will do.
 */
private fun RomStatus.describedBy(): String = when (val match = spec.match) {
    is RomMatch.Images -> FileSize.inBytes(match.images.first().size)
    is RomMatch.Contents -> identity ?: "ANY VERSION"
}

/** A model under its system's heading: its name, and READY, or MISSING (red) while it lacks a ROM. */
@Composable
private fun ModelTag(label: String, ready: Boolean) {
    val colour = if (ready) PocketTheme.colors.Phosphor else PocketTheme.colors.RomError
    Row(
        modifier = Modifier
            .background(PocketTheme.colors.Panel, RoundedCornerShape(4.dp))
            .border(1.dp, if (ready) PocketTheme.colors.Divider else PocketTheme.colors.RomErrorDeep, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = PocketTheme.colors.PhosphorBright, fontFamily = PocketTheme.fontFamily, fontSize = 10.sp)
        Text(
            if (ready) "READY" else "MISSING",
            color = colour,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun RomSetupButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        label,
        color = if (enabled) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 9.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(PocketTheme.colors.PanelRaised, RoundedCornerShape(4.dp))
            .border(1.dp, PocketTheme.colors.Divider, RoundedCornerShape(4.dp))
            .phosphorClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

private fun RomValidationState.displayLabel(): String = when (this) {
    RomValidationState.MISSING -> "MISSING"
    RomValidationState.INVALID_SIZE -> "WRONG SIZE"
    RomValidationState.INVALID_HASH -> "WRONG HASH"
    RomValidationState.INVALID_CONTENTS -> "WRONG FILE"
    RomValidationState.VALID -> "PRESENT"
}

/** A missing row's pulse: lit and dimmed this many times, each way this long: slow and long enough to catch the eye, 5 seconds in all. */
private const val PULSES = 5
private const val PULSE_MS = 500

/** How long CheckingFolder's words take to fade, and as long to come back. */
private const val CHECKING_BREATH_MS = 700
