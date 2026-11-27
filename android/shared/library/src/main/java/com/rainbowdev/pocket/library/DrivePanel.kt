@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.remembersFocus
import androidx.compose.runtime.remember
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.design.components.LockIcon
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.media.DriveContents

/** The machine's drives, a row each in the panel, and what can be done to them. */
class DriveControls(
    val drives: List<DriveContents>,
    /** Where a disk tapped in the plain list goes. */
    val targetDrive: SlotId,
    val onTargetDriveChange: (SlotId) -> Unit,
    val onEject: (SlotId) -> Unit,
    /** For the drives that take WRITE PROTECT. */
    val isWriteProtected: (drive: SlotId) -> Boolean = { false },
    val onWriteProtect: ((drive: SlotId, on: Boolean) -> Unit)? = null
)

/**
 * The browser's left panel: the [drives] (with a target drive to pick unless
 * [gridMode]) and the family's [familyRows], or what a disk is being chosen
 * for ([choosingFor], with CANCEL); below them the disk folder's state, SET
 * FOLDER and, in a build with online libraries ([hasOnlineLibraries]), ONLINE
 * LIBRARIES ([onOpenOnline]), which needs the folder set first.
 */
@Composable
internal fun DrivePanel(
    drives: DriveControls,
    gridMode: Boolean,
    familyRows: @Composable () -> Unit,
    choosingFor: String?,
    onCancelChoosing: () -> Unit,
    hasDiskFolder: Boolean,
    onSetFolder: () -> Unit,
    hasOnlineLibraries: Boolean,
    onOpenOnline: () -> Unit,
    modifier: Modifier
) {
    val colors = PocketTheme.colors
    Column(modifier = modifier.padding(16.dp)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            if (choosingFor != null) {
                Text(
                    text = choosingFor,
                    color = colors.PhosphorBright,
                    fontSize = 12.sp,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                LibraryButton("Cancel", onClick = onCancelChoosing)
            } else {
                Text(
                    text = "DRIVES",
                    color = colors.PhosphorBright,
                    fontSize = 10.sp,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold
                )
                // The target drive is for the plain list only. In the grid,
                // drives are chosen on the game page (a button per drive),
                // so the rows just show what's in each drive, with eject.
                if (!gridMode) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "TAP DRIVE TO SELECT TARGET",
                        color = colors.PhosphorMuted,
                        fontSize = 9.sp,
                        fontFamily = PocketTheme.fontFamily
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                fun target(drive: SlotId): (() -> Unit)? = if (gridMode) null else { { drives.onTargetDriveChange(drive) } }
                fun protect(drive: SlotId): ((Boolean) -> Unit)? = drives.onWriteProtect?.let { set -> { on -> set(drive, on) } }
                val padlockHint = drives.drives.firstOrNull { it.slot.takesWriteProtect }?.slot
                drives.drives.forEachIndexed { index, drive ->
                    if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                    val id = drive.slot.id
                    val protects = drive.slot.takesWriteProtect
                    DriveStatusRow(
                        label = drive.slot.label,
                        diskName = drive.diskName,
                        isActive = !gridMode && drives.targetDrive == id,
                        onTap = target(id),
                        writeProtected = protects && drives.isWriteProtected(id),
                        onWriteProtect = if (protects) protect(id) else null,
                        hintPadlock = drive.slot == padlockHint
                    ) { drives.onEject(id) }
                }
                familyRows()
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (hasDiskFolder) "✓ Folder set" else "No folder set",
                color = if (hasDiskFolder) colors.PhosphorMuted else colors.ErrorPanel,
                fontSize = 11.sp,
                fontFamily = PocketTheme.fontFamily
            )
            LibraryButton(
                if (hasDiskFolder) "Change Folder" else "Set Folder",
                Modifier.remembersFocus("folder"),
                onSetFolder
            )
            if (hasOnlineLibraries) {
                LibraryButton(if (hasDiskFolder) ONLINE_LIBRARIES else "$ONLINE_LIBRARIES · Set Folder", Modifier.remembersFocus("online")) {
                    if (hasDiskFolder) onOpenOnline() else onSetFolder()
                }
            }
        }
    }
}

/**
 * One drive in the panel. [onTap] null: not tappable (the grid has no target
 * drive); eject still works. [onWriteProtect] non-null adds the write-protect
 * padlock (shut, on silver, while on), shown only while a disk is in.
 */
@Composable
fun DriveStatusRow(
    label: String,
    diskName: String?,
    isActive: Boolean,
    onTap: (() -> Unit)?,
    writeProtected: Boolean = false,
    onWriteProtect: ((Boolean) -> Unit)? = null,
    /** Tag its padlock for the padlock's hint (the first drive that has one). */
    hintPadlock: Boolean = false,
    /** What an empty row says. */
    emptyLabel: String = "empty",
    onEject: () -> Unit
) {
    // A controller: ▲ ▼ land on the drive (in grid view, where tapping it does nothing, on its first
    // button), its 🔒 and ⏏ only from it with ◀ ▶ (FocusRow). Numbered among those shown.
    val buttons = remember { FocusRow() }
    val padlockAt = if (onTap != null) 1 else 0
    val ejectAt = padlockAt + if (onWriteProtect != null) 1 else 0
    Row(
        modifier = Modifier
            .focusRow(buttons)
            .then(if (onTap != null) Modifier.remembersFocus("$label drive").rowItem(buttons, 0) else Modifier)
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) PocketTheme.colors.ActiveFill else PocketTheme.colors.PanelRaised)
            .border(1.dp, if (isActive) PocketTheme.colors.Phosphor else PocketTheme.colors.BorderMuted, RoundedCornerShape(6.dp))
            .then(if (onTap != null) Modifier.phosphorClickable(onClick = onTap) else Modifier)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (isActive) PocketTheme.colors.Phosphor else PocketTheme.colors.PhosphorMuted,
            fontSize = 14.sp,
            fontFamily = PocketTheme.fontFamily,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = diskName ?: emptyLabel,
            color = if (diskName != null) PocketTheme.colors.PhosphorBright else PocketTheme.colors.PhosphorMuted,
            fontSize = 12.sp,
            fontFamily = PocketTheme.fontFamily,
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .basicMarquee(iterations = Int.MAX_VALUE)
        )
        if (diskName != null) {
            if (onWriteProtect != null) {
                Spacer(modifier = Modifier.width(6.dp))
                // Shut padlock on silver while write-protected (the toolbar's
                // drive pill goes silver too, like the sticker on a real disk's
                // notch); open padlock, no fill, while writes are allowed.
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (writeProtected) PocketTheme.colors.Silver else PocketTheme.colors.Panel)
                        .border(
                            1.dp,
                            if (writeProtected) PocketTheme.colors.Silver else PocketTheme.colors.BorderMuted,
                            RoundedCornerShape(4.dp)
                        )
                        .remembersFocus("$label padlock")
                        .rowItem(buttons, padlockAt)
                        .phosphorClickable(onClick = { onWriteProtect(!writeProtected) })
                        .hintTarget(HintTarget.DRIVE_PADLOCK, enabled = hintPadlock)
                        .semantics {
                            contentDescription = if (writeProtected) {
                                "$label write-protected: tap to allow writes"
                            } else {
                                "$label: tap to write-protect"
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    LockIcon(
                        locked = writeProtected,
                        color = if (writeProtected) PocketTheme.colors.Background else PocketTheme.colors.PhosphorMuted,
                        size = 15.dp
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "⏏",
                color = PocketTheme.colors.ErrorDark,
                fontSize = 18.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(PocketTheme.colors.ErrorPanelBg)
                    .remembersFocus("$label eject")
                    .rowItem(buttons, ejectAt)
                    .phosphorClickable(onClick = onEject)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun LibraryButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text = label,
        color = PocketTheme.colors.PhosphorBright,
        fontSize = 11.sp,
        fontFamily = PocketTheme.fontFamily,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PocketTheme.colors.Panel)
            .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
