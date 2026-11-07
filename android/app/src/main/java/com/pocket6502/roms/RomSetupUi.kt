package com.pocket6502.roms

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.ui.components.blockTouchesBehind
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

/** A row of MODEL AVAILABILITY: the model's [id] (its native id) and its name. */
data class RomSetupModel(val id: Int, val label: String)

@Composable
fun RomSetupOverlay(
    /** The models SYS → MODEL offers, in its order. */
    models: List<RomSetupModel>,
    statuses: List<RomStatus>,
    bundledRomsAvailable: Boolean,
    folderLabel: String?,
    busy: Boolean,
    message: String?,
    canClose: Boolean,
    onSelectFolder: () -> Unit,
    onRescan: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    fun modelIsReady(modelId: Int): Boolean =
        RomCatalog.readyFor(modelId, statuses, bundledRomsAvailable)
    fun isBuiltIn(status: RomStatus): Boolean = bundledRomsAvailable && status.spec.bundled
    fun isUsable(status: RomStatus): Boolean = isBuiltIn(status) || status.state == RomValidationState.VALID
    val statusGroups = listOf(
        "MACHINE ROMS" to statuses.filter {
            it.spec.models.isNotEmpty() && "Video" !in it.spec.canonicalName
        },
        "CHARACTER ROMS" to statuses.filter {
            "Video" in it.spec.canonicalName
        },
        "CONTROLLER FIRMWARE" to statuses.filter {
            it.spec.models.isEmpty()
        }
    )
    // The "why it's red" hint: the first ROM, in screen order, that can't be used.
    val firstUnusable = statusGroups.flatMap { it.second }
        .firstOrNull { !isUsable(it) }?.spec?.canonicalName
    val firstIigs = statusGroups.flatMap { it.second }.firstOrNull { RomCatalog.isIigs(it.spec) }?.spec?.canonicalName

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Pocket6502Colors.Background)
            .blockTouchesBehind()
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(230.dp)
                    .fillMaxHeight()
                    .background(Pocket6502Colors.Panel, RoundedCornerShape(8.dp))
                    .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(8.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "ROM SETUP",
                        color = Pocket6502Colors.Phosphor,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "HELP \u203A",
                        color = Pocket6502Colors.PhosphorBright,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .hintTarget(HintTarget.ROM_HELP_LINK)
                            .background(Pocket6502Colors.PanelRaised, RoundedCornerShape(4.dp))
                            .border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(4.dp))
                            .phosphorClickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(ROM_SETUP_HELP_URL))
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
                    color = Pocket6502Colors.PhosphorMuted,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 11.sp
                )
                Text(
                    "MODEL AVAILABILITY",
                    color = Pocket6502Colors.PhosphorMuted,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
                models.forEach { model ->
                    val ready = modelIsReady(model.id)
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            model.label,
                            color = Pocket6502Colors.PhosphorMuted,
                            fontFamily = Pocket6502FontFamily,
                            fontSize = 9.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (ready) "READY" else "MISSING",
                            color = if (ready) {
                                Pocket6502Colors.Phosphor
                            } else {
                                Pocket6502Colors.RomError
                            },
                            fontFamily = Pocket6502FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                }
                Text(
                    folderLabel ?: "No ROM folder selected",
                    color = if (folderLabel == null) {
                        Pocket6502Colors.RomErrorDark
                    } else {
                        Pocket6502Colors.PhosphorBright
                    },
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                message?.let {
                    Text(
                        it,
                        color = Pocket6502Colors.RomWarning,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 10.sp
                    )
                }
                RomSetupButton(
                    label = if (folderLabel == null) "SELECT FOLDER" else "CHANGE FOLDER",
                    enabled = !busy,
                    onClick = onSelectFolder,
                    modifier = Modifier.hintTarget(
                        HintTarget.ROM_SELECT_FOLDER,
                        enabled = folderLabel == null && !bundledRomsAvailable
                    )
                )
                RomSetupButton(
                    "RESCAN", folderLabel != null && !busy, onRescan,
                    modifier = Modifier.hintTarget(HintTarget.ROM_RESCAN_BUTTON, enabled = folderLabel != null)
                )
                if (canClose) {
                    RomSetupButton("CLOSE", !busy, onClose)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                statusGroups.forEach { (section, sectionStatuses) ->
                    item(key = section) {
                        Text(
                            section,
                            color = Pocket6502Colors.PhosphorMuted,
                            fontFamily = Pocket6502FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(sectionStatuses, key = { it.spec.canonicalName }) { status ->
                    val source = when {
                        status.state == RomValidationState.VALID -> "PRESENT"
                        isBuiltIn(status) -> "BUNDLED"
                        else -> status.state.displayLabel()
                    }
                    val usable = isUsable(status)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .hintTarget(HintTarget.ROM_UNUSABLE_ROW, enabled = status.spec.canonicalName == firstUnusable)
                            .hintTarget(HintTarget.ROM_IIGS_ROW, enabled = status.spec.canonicalName == firstIigs)
                            .background(Pocket6502Colors.Panel, RoundedCornerShape(5.dp))
                            .border(
                                1.dp,
                                if (!usable) Pocket6502Colors.RomErrorDeep
                                else Pocket6502Colors.Divider,
                                RoundedCornerShape(5.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                status.spec.canonicalName,
                                color = Pocket6502Colors.PhosphorBright,
                                fontFamily = Pocket6502FontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                "${status.spec.size} bytes · ${status.spec.usageLabel()}",
                                color = Pocket6502Colors.PhosphorMuted,
                                fontFamily = Pocket6502FontFamily,
                                fontSize = 9.sp
                            )
                        }
                        Text(
                            source,
                            color = if (usable) Pocket6502Colors.Phosphor else Pocket6502Colors.RomError,
                            fontFamily = Pocket6502FontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    }
                }
                }
            }
        }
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
        color = if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorMuted,
        fontFamily = Pocket6502FontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        modifier = modifier
            .fillMaxWidth()
            .background(Pocket6502Colors.PanelRaised, RoundedCornerShape(4.dp))
            .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(4.dp))
            .phosphorClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

private const val ROM_SETUP_HELP_URL =
    "https://rainbowdev-studio.gitlab.io/pocket6502/help.html#rom-setup"

private fun RomValidationState.displayLabel(): String = when (this) {
    RomValidationState.MISSING -> "MISSING"
    RomValidationState.INVALID_SIZE -> "WRONG SIZE"
    RomValidationState.INVALID_HASH -> "WRONG HASH"
    RomValidationState.VALID -> "PRESENT"
}

private fun RomSpec.usageLabel(): String = IigsRom.forFile(canonicalName)
    ?.let { "APPLE IIgs · ROM ${it.label}" }
    ?: appleIIUsageLabel()

private fun RomSpec.appleIIUsageLabel(): String = when {
    requiredForFloppy -> "II AND IIe · FLOPPY"
    requiredForHardDisk -> "II AND IIe · HARD DISK"
    models == setOf(0) -> "APPLE II"
    models == setOf(1) -> "APPLE II PLUS"
    models == setOf(2) -> "IIe ORIGINAL"
    models == setOf(3) -> "IIe ENHANCED"
    models == setOf(0, 1) -> "APPLE II / II PLUS"
    models == setOf(2, 3) -> "IIe ORIGINAL / IIe ENHANCED"
    else -> "OPTIONAL"
}
