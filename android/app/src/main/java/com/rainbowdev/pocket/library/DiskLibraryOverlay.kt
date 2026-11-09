@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.library

import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.design.components.LockIcon
import com.rainbowdev.pocket.design.components.blockTouchesBehind
import com.rainbowdev.pocket.design.hints.HintTarget
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.media.DiskChoice
import com.rainbowdev.pocket.media.DriveContents
import com.rainbowdev.pocket.media.holds
import com.rainbowdev.pocket.media.target
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DiskLibrary(
    diskFolderFiles: List<FolderEntry>,
    diskFolderSubdirs: List<FolderEntry>,
    canGoBack: Boolean,
    downloadFolder: DocumentFile?,
    /** The machine's drives, a row each. */
    drives: List<DriveContents>,
    hasDiskFolder: Boolean,
    targetDrive: SlotId,
    onTargetDriveChange: (SlotId) -> Unit,
    onSelectDocument: (FolderEntry) -> Unit,
    onNavigateInto: (FolderEntry) -> Unit,
    onNavigateBack: () -> Unit,
    onEjectDrive: (SlotId) -> Unit,
    /** For the drives that take WRITE PROTECT. */
    isWriteProtected: (drive: SlotId) -> Boolean = { false },
    onWriteProtect: ((drive: SlotId, on: Boolean) -> Unit)? = null,
    onSetFolder: () -> Unit,
    onRefreshFolder: () -> Unit,
    onDismiss: () -> Unit,
    /** The game grid (null shows only the file list, as before). */
    gameGrid: (@Composable (Modifier, onShowList: () -> Unit) -> Unit)? = null,
    /** The family's rows under the drives (the IIgs's GS/OS row). */
    familyRows: @Composable () -> Unit = {},
    /**
     * Set when the browser is open to choose a disk for something other than
     * a drive ([DiskChoice.prompt]): what to say in place of the drives,
     * with CANCEL ([onCancelChoosing]).
     */
    choosingFor: String? = null,
    onCancelChoosing: () -> Unit = {}
) {
    val colors = PocketTheme.colors
    var downloadMode by remember { mutableStateOf(false) }
    val onlineLibrary = LocalOnlineLibrary.current
    var showOnline by remember { mutableStateOf(false) }
    var showGrid by rememberSaveable { mutableStateOf(true) }
    val panelScrollState = rememberScrollState()
    val localListState = rememberLazyListState()
    // Every type badge is as wide as a three-letter one, so names line up
    // whether the file is .DSK or .DO / .PO / .GZ.
    val badgeStyle = TextStyle(
        fontSize = 9.sp,
        fontFamily = PocketTheme.fontFamily,
        fontWeight = FontWeight.Bold
    )
    val badgeTextMeasurer = rememberTextMeasurer()
    val badgeTextWidth = with(LocalDensity.current) {
        badgeTextMeasurer.measure("WWW", badgeStyle).size.width.toDp()
    }

    fun badgeColor(ext: String): Color = when (ext) {
        "hdv" -> colors.DiskHdv
        "woz" -> colors.DiskWoz
        "2mg", "2img" -> colors.Disk2mg
        "nib" -> colors.DiskNib
        "zip", "gz" -> colors.DiskZip
        else -> colors.DiskOther
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.Background)
            .blockTouchesBehind()
    ) {
        val containerWidth = constraints.maxWidth
        val halfWidthPx = containerWidth / 2
        val halfWidth = with(LocalDensity.current) { halfWidthPx.toDp() }
        // With the game grid, the drive panel is narrower so four cards fit a
        // row (DISK_BROWSER_DESIGN.md section 3). The online library's browser
        // still slides in over half the screen.
        val gridMode = gameGrid != null && showGrid && !downloadMode
        val drivePanelWidth = if (gridMode) minOf(halfWidth, maxOf(260.dp, maxWidth * 0.29f)) else halfWidth
        val listWidth = if (gridMode) maxWidth - drivePanelWidth else halfWidth

        LaunchedEffect(downloadMode, halfWidthPx) {
            if (downloadMode) {
                withFrameNanos { }
                panelScrollState.animateScrollTo(
                    value = halfWidthPx,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f)
                )
            } else {
                panelScrollState.animateScrollTo(
                    value = 0,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f)
                )
                showOnline = false
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(panelScrollState, enabled = false)
        ) {
            Column(
                modifier = Modifier
                    .width(drivePanelWidth)
                    .fillMaxHeight()
                    .background(colors.Panel)
                    .padding(16.dp)
            ) {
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
                        LibraryButton("Cancel", onCancelChoosing)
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
                        fun target(drive: SlotId): (() -> Unit)? = if (gridMode) null else { { onTargetDriveChange(drive) } }
                        fun protect(drive: SlotId): ((Boolean) -> Unit)? = onWriteProtect?.let { set -> { on -> set(drive, on) } }
                        val padlockHint = drives.firstOrNull { it.slot.takesWriteProtect }?.slot
                        drives.forEachIndexed { index, drive ->
                            if (index > 0) Spacer(modifier = Modifier.height(8.dp))
                            val id = drive.slot.id
                            val protects = drive.slot.takesWriteProtect
                            DriveStatusRow(
                                label = drive.slot.label,
                                diskName = drive.diskName,
                                isActive = !gridMode && targetDrive == id,
                                onTap = target(id),
                                writeProtected = protects && isWriteProtected(id),
                                onWriteProtect = if (protects) protect(id) else null,
                                hintPadlock = drive.slot == padlockHint
                            ) { onEjectDrive(id) }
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
                        onSetFolder
                    )
                    if (onlineLibrary != null) {
                        LibraryButton(if (hasDiskFolder) onlineLibrary.name else "${onlineLibrary.name} · Set Folder") {
                            if (hasDiskFolder) {
                                showOnline = true
                                downloadMode = true
                            } else {
                                onSetFolder()
                            }
                        }
                    }
                }
            }

            if (gridMode) {
                gameGrid!!(
                    Modifier
                        .width(listWidth)
                        .fillMaxHeight()
                        .background(colors.Background)
                ) { showGrid = false }
            } else Column(
                modifier = Modifier
                    .width(halfWidth)
                    .fillMaxHeight()
                    .background(colors.Background)
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp)
            ) {
                val totalCount = diskFolderFiles.size + diskFolderSubdirs.size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (canGoBack) "← .. / LOCAL ($totalCount)" else "LOCAL ($totalCount)",
                        color = colors.PhosphorBright,
                        fontSize = 10.sp,
                        fontFamily = PocketTheme.fontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (gameGrid != null && !downloadMode) {
                        SmallButton("▦ GRID") { showGrid = true }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (!downloadMode) {
                        CloseButton(onClick = onDismiss)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (hasDiskFolder && (diskFolderFiles.isNotEmpty() || diskFolderSubdirs.isNotEmpty() || canGoBack)) {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            state = localListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                        if (canGoBack) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.PanelRaised)
                                        .phosphorClickable { onNavigateBack() }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("←", color = colors.PhosphorDim, fontSize = 14.sp, fontFamily = PocketTheme.fontFamily, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("..", color = colors.PhosphorDim, fontSize = 13.sp, fontFamily = PocketTheme.fontFamily)
                                }
                            }
                        }
                        items(diskFolderSubdirs.size) { index ->
                            val folder = diskFolderSubdirs[index]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.Panel)
                                    .phosphorClickable { onNavigateInto(folder) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("📁", fontSize = 12.sp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = folder.name,
                                    color = colors.PhosphorMuted,
                                    fontSize = 13.sp,
                                    fontFamily = PocketTheme.fontFamily,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .basicMarquee()
                                )
                            }
                        }
                        items(diskFolderFiles.size) { index ->
                            val doc = diskFolderFiles[index]
                            val fullName = doc.name
                            val ext = fullName.substringAfterLast('.', "").lowercase()
                            val displayName = fullName.substringBeforeLast('.')
                            val isCurrent = !downloadMode && drives.holds(fullName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isCurrent) colors.ActiveFill else colors.Panel)
                                    .phosphorClickable(enabled = !downloadMode) { onSelectDocument(doc) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ext.uppercase(),
                                    color = badgeColor(ext),
                                    style = badgeStyle,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .background(colors.DarkSurface, RoundedCornerShape(3.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .width(badgeTextWidth)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = displayName,
                                    color = if (isCurrent) colors.Phosphor else colors.PhosphorBright,
                                    fontSize = 13.sp,
                                    fontFamily = PocketTheme.fontFamily,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .basicMarquee()
                                )
                            }
                        }
                        }
                        FastScrollThumb(
                            state = localListState,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                        )
                    }
                } else if (hasDiskFolder) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No disk images found", color = colors.PhosphorMuted, fontSize = 13.sp, fontFamily = PocketTheme.fontFamily)
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No disks yet", color = colors.PhosphorMuted, fontSize = 14.sp, fontFamily = PocketTheme.fontFamily)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Set a folder to get started", color = colors.PhosphorMuted, fontSize = 11.sp, fontFamily = PocketTheme.fontFamily)
                        }
                    }
                }
            }

            onlineLibrary?.BrowserPanel(
                visible = showOnline,
                downloadFolder = downloadFolder,
                onRefreshFolder = onRefreshFolder,
                onClose = { downloadMode = false },
                modifier = Modifier
                    .width(halfWidth)
                    .fillMaxHeight()
            )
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
    Row(
        modifier = Modifier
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
                    .phosphorClickable(onClick = onEject)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun FastScrollThumb(
    state: LazyListState,
    modifier: Modifier = Modifier
) {
    val layoutInfo = state.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    val visibleItems = layoutInfo.visibleItemsInfo
    if (totalItems == 0 || visibleItems.isEmpty()) return

    val viewportHeight = (
        layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
    ).toFloat().coerceAtLeast(1f)
    val spacing = layoutInfo.mainAxisItemSpacing.toFloat()
    val averageItemSize = visibleItems
        .map { it.size }
        .average()
        .toFloat()
        .coerceAtLeast(1f)
    val itemStride = averageItemSize + spacing
    val contentHeight = averageItemSize * totalItems +
        spacing * (totalItems - 1).coerceAtLeast(0)
    val scrollableRange = (contentHeight - viewportHeight).coerceAtLeast(0f)

    var dragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf(0f) }
    var dragScrollableRange by remember { mutableStateOf(1f) }
    var dragItemStride by remember { mutableStateOf(1f) }
    var dragTotalItems by remember { mutableStateOf(0) }

    if (scrollableRange < 1f && !dragging) return

    val currentScroll = state.firstVisibleItemIndex * itemStride +
        state.firstVisibleItemScrollOffset
    val listProgress = if (scrollableRange > 0f) {
        (currentScroll / scrollableRange).coerceIn(0f, 1f)
    } else {
        0f
    }

    val latestListProgress by rememberUpdatedState(listProgress)
    val latestScrollableRange by rememberUpdatedState(scrollableRange)
    val latestItemStride by rememberUpdatedState(itemStride)
    val latestTotalItems by rememberUpdatedState(totalItems)

    BoxWithConstraints(
        modifier = modifier.width(30.dp)
    ) {
        val density = LocalDensity.current
        val trackHeightPx = with(density) { maxHeight.toPx() }
        val thumbHeight = 48.dp.coerceAtMost(maxHeight * 0.45f)
        val thumbHeightPx = with(density) { thumbHeight.toPx() }
        val maxTravelPx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)
        val maxTravel = with(density) { maxTravelPx.toDp() }
        val displayProgress = if (dragging) dragProgress else listProgress
        val thumbOffset = maxTravel * displayProgress
        val latestMaxTravelPx by rememberUpdatedState(maxTravelPx)
        val latestThumbHeightPx by rememberUpdatedState(thumbHeightPx)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val scrollScope = CoroutineScope(currentCoroutineContext())
                    var scrollJob: Job? = null

                    fun scrollToFraction(
                        fraction: Float,
                        range: Float,
                        stride: Float,
                        items: Int
                    ) {
                        val clamped = fraction.coerceIn(0f, 1f)
                        scrollJob?.cancel()
                        scrollJob = scrollScope.launch {
                            when {
                                clamped <= 0f -> state.scrollToItem(0, 0)
                                clamped >= 1f -> state.scrollToItem(
                                    (items - 1).coerceAtLeast(0),
                                    Int.MAX_VALUE / 2
                                )
                                else -> {
                                    val target = clamped * range
                                    val step = stride.coerceAtLeast(1f)
                                    val index = (target / step).toInt()
                                        .coerceIn(0, (items - 1).coerceAtLeast(0))
                                    val offset = (target - index * step)
                                        .roundToInt()
                                        .coerceAtLeast(0)
                                    state.scrollToItem(index, offset)
                                }
                            }
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val travelPx = latestMaxTravelPx
                        val thumbPx = latestThumbHeightPx
                        if (travelPx <= 0f) return@awaitEachGesture

                        val thumbTop = travelPx * latestListProgress
                        val grabOffsetY = if (
                            down.position.y in (thumbTop - 8f)..(thumbTop + thumbPx + 8f)
                        ) {
                            (down.position.y - thumbTop).coerceIn(0f, thumbPx)
                        } else {
                            thumbPx / 2f
                        }

                        dragScrollableRange = latestScrollableRange.coerceAtLeast(1f)
                        dragItemStride = latestItemStride.coerceAtLeast(1f)
                        dragTotalItems = latestTotalItems
                        dragging = true

                        fun fractionForY(y: Float): Float =
                            ((y - grabOffsetY) / travelPx).coerceIn(0f, 1f)

                        dragProgress = fractionForY(down.position.y)
                        scrollToFraction(
                            dragProgress,
                            dragScrollableRange,
                            dragItemStride,
                            dragTotalItems
                        )

                        try {
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes
                                    .firstOrNull { it.id == down.id }
                                    ?: break
                                if (!change.pressed) break
                                change.consume()
                                dragProgress = fractionForY(change.position.y)
                                scrollToFraction(
                                    dragProgress,
                                    dragScrollableRange,
                                    dragItemStride,
                                    dragTotalItems
                                )
                            }
                        } finally {
                            scrollToFraction(
                                dragProgress,
                                dragScrollableRange,
                                dragItemStride,
                                dragTotalItems
                            )
                            dragging = false
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = thumbOffset)
                    .width(30.dp)
                    .height(thumbHeight)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(if (dragging) 24.dp else 20.dp)
                        .fillMaxHeight()
                        .background(
                            if (dragging) PocketTheme.colors.Success else PocketTheme.colors.SuccessDim,
                            RoundedCornerShape(10.dp)
                        )
                )
            }
        }
    }
}

@Composable
fun LibraryButton(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = PocketTheme.colors.PhosphorBright,
        fontSize = 11.sp,
        fontFamily = PocketTheme.fontFamily,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PocketTheme.colors.Panel)
            .border(1.dp, PocketTheme.colors.PhosphorDim, RoundedCornerShape(4.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
