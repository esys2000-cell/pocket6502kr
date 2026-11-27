package com.rainbowdev.pocket.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import com.rainbowdev.pocket.design.components.LocalFocusMemory
import com.rainbowdev.pocket.design.components.FocusMemory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.onFocusChanged
import com.rainbowdev.pocket.design.components.focusPane
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import com.rainbowdev.pocket.design.components.focusFirstWhenShown
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.rainbowdev.pocket.design.components.blockTouchesBehind
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.media.DiskChoice
import com.rainbowdev.pocket.media.DiskPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The disk browser: the drive panel ([drives]) beside the game grid
 * ([gameGrid]) or the plain [list], and ONLINE LIBRARIES with each online
 * library's browser, which slide in over the list (DISK_BROWSER_DESIGN.md
 * section 3).
 */
@Composable
fun DiskLibrary(
    list: DiskFileList,
    drives: DriveControls,
    hasDiskFolder: Boolean,
    /** Where the online library saves what it downloads: the folder shown. */
    downloadFolder: DiskPlace?,
    onSetFolder: () -> Unit,
    onSaved: (DownloadSaved) -> Unit,
    onDismiss: () -> Unit,
    /** The game grid (null shows only the file list). */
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
    val onlineLibraries = LocalOnlineLibraries.current
    // Beside the pane while online: ONLINE LIBRARIES (null), or the library whose browser is open.
    var openLibrary by remember { mutableStateOf<OnlineLibrary?>(null) }
    var showOnline by remember { mutableStateOf(false) }
    var showGrid by rememberSaveable { mutableStateOf(true) }
    // ☰ LIST and ▦ GRID pressed, counted: each hands the focus to the pane swapped in.
    var paneSwaps by remember { mutableIntStateOf(0) }
    // The online pane was up: closing it hands the focus back to the files.
    var onlineWasOpen by remember { mutableStateOf(false) }
    // How far the app has slid the row of panes left to show the online pane, in pixels. An offset the
    // app animates, not a scroller: when a controller's d-pad moves the focus, Compose scrolls every
    // scroller round it to show the focused item, which slid the online pane away on its own.
    val panelSlide = remember { Animatable(0f) }
    // A controller enters the library at the pane shown, the cards or the list, not at the drive panel's first button.
    val paneEntries = remember { LibraryPane.entries.associateWith { FocusRequester() } }
    val paneEntry = paneEntries.getValue(LibraryPane.FILES)
    // The pane a controller's focus is in, and where it was last in each (◀ ▶ go back there).
    var paneNow by remember { mutableStateOf(LibraryPane.FILES) }
    val paneMemories = remember { LibraryPane.entries.associateWith { FocusMemory() } }
    /** [pane] takes the focus: where it was last there, else its first item. */
    fun enter(pane: LibraryPane) {
        // DIAGNOSTIC (temporary)
        Log.d("PocketFocus", "library enters pane $pane")
        if (!paneMemories.getValue(pane).restore()) paneEntries.getValue(pane).requestFocus()
    }
    val inputMode = LocalInputModeManager.current.inputMode

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.Background)
            .clipToBounds()
            .blockTouchesBehind()
            .focusRestorer(paneEntry)
    ) {
        val containerWidth = constraints.maxWidth
        val halfWidthPx = containerWidth / 2
        val halfWidth = with(LocalDensity.current) { halfWidthPx.toDp() }
        // With the game grid, the drive panel is narrower so four cards fit a
        // row (DISK_BROWSER_DESIGN.md section 3). The online library's browser
        // still slides in over half the screen.
        val grid = gameGrid?.takeIf { showGrid && !downloadMode }
        val drivePanelWidth = if (grid != null) minOf(halfWidth, maxOf(260.dp, maxWidth * 0.29f)) else halfWidth
        val listWidth = if (grid != null) maxWidth - drivePanelWidth else halfWidth

        // ☰ LIST and ▦ GRID swap the pane: the button pressed went with the old one, so the new one takes the focus.
        // ☰ LIST and ▦ GRID swap the pane: the button pressed went with the old one, so the new one takes the
        // focus. Only for a swap: as the library opens, the screen gives the focus (HoldsFocus), no one else.
        LaunchedEffect(paneSwaps) {
            if (paneSwaps > 0 && inputMode == InputMode.Keyboard) enter(LibraryPane.FILES)
        }
        LaunchedEffect(downloadMode, halfWidthPx) {
            if (downloadMode) {
                onlineWasOpen = true
                withFrameNanos { }
                panelSlide.animateTo(
                    targetValue = halfWidthPx.toFloat(),
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f)
                )
            } else {
                panelSlide.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f)
                )
                showOnline = false
                // The online pane took its focus with it: a controller goes back to the files, where it was last.
                // Only once it was open: as the library opens, the screen gives the focus.
                if (onlineWasOpen) {
                    onlineWasOpen = false
                    if (inputMode == InputMode.Keyboard) enter(LibraryPane.FILES)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxHeight()
                // The panes side by side, wider than the screen, slid left by the app alone.
                .wrapContentWidth(Alignment.Start, unbounded = true)
                .offset { IntOffset(-panelSlide.value.roundToInt(), 0) }
                // A controller's ◀ ▶ that nothing in a pane took (a row's buttons, the grid's cards): the pane
                // beside, where it was last; never a diagonal search. The drives are off the screen while the
                // online pane is up.
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    // DIAGNOSTIC (temporary)
                    Log.d("PocketFocus", "panes row got ${event.key} with focus in $paneNow")
                    val step = when (event.key) {
                        Key.DirectionLeft -> -1
                        Key.DirectionRight -> 1
                        else -> return@onKeyEvent false
                    }
                    val shown = if (downloadMode) listOf(LibraryPane.FILES, LibraryPane.ONLINE) else listOf(LibraryPane.DRIVES, LibraryPane.FILES)
                    shown.getOrNull(shown.indexOf(paneNow) + step)?.let(::enter)
                    true
                }
        ) {
            // Each pane notes where a controller's focus was in it last (FocusMemory), for ◀ ▶ back into it.
            CompositionLocalProvider(LocalFocusMemory provides paneMemories.getValue(LibraryPane.DRIVES)) {
                DrivePanel(
                    drives = drives,
                    gridMode = grid != null,
                    familyRows = familyRows,
                    choosingFor = choosingFor,
                    onCancelChoosing = onCancelChoosing,
                    hasDiskFolder = hasDiskFolder,
                    onSetFolder = onSetFolder,
                    hasOnlineLibraries = onlineLibraries.isNotEmpty(),
                    onOpenOnline = {
                        openLibrary = null
                        showOnline = true
                        downloadMode = true
                    },
                    modifier = Modifier
                        .onFocusChanged { if (it.hasFocus) paneNow = LibraryPane.DRIVES }
                        .focusPane(paneEntries.getValue(LibraryPane.DRIVES))
                        .width(drivePanelWidth)
                        .fillMaxHeight()
                        .background(colors.Panel)
                )
            }

            CompositionLocalProvider(LocalFocusMemory provides paneMemories.getValue(LibraryPane.FILES)) {
                if (grid != null) {
                    grid(
                        Modifier
                            .onFocusChanged { if (it.hasFocus) paneNow = LibraryPane.FILES }
                            .focusPane(paneEntry)
                            .width(listWidth)
                            .fillMaxHeight()
                            .background(colors.Background)
                    ) {
                        showGrid = false
                        paneSwaps++
                    }
                } else {
                    DiskFileListPane(
                        list = list,
                        hasDiskFolder = hasDiskFolder,
                        drives = drives.drives,
                        downloading = downloadMode,
                        onShowGrid = gameGrid?.let { { showGrid = true; paneSwaps++ } },
                        onDismiss = onDismiss,
                        modifier = Modifier
                            .onFocusChanged { if (it.hasFocus) paneNow = LibraryPane.FILES }
                            .focusPane(paneEntry)
                            .width(halfWidth)
                            .fillMaxHeight()
                            .background(colors.Background)
                    )
                }
            }

            // The online pane: a controller's d-pad goes to its first item as it shows (the list, a library's browser).
            val onlineModifier = Modifier.width(halfWidth).fillMaxHeight()
                .onFocusChanged { if (it.hasFocus) paneNow = LibraryPane.ONLINE }
                .focusPane(paneEntries.getValue(LibraryPane.ONLINE))
                .focusFirstWhenShown()
            val library = openLibrary
            // Back (a controller's B too): a library's browser goes up to the list, the list closes the online pane.
            BackHandler(enabled = showOnline && library != null) { openLibrary = null }
            BackHandler(enabled = showOnline && library == null) { downloadMode = false }
            if (library == null) {
                if (showOnline) {
                    OnlineLibraryList(onlineLibraries, onOpen = { openLibrary = it }, onClose = { downloadMode = false }, modifier = onlineModifier)
                }
            } else {
                // Keyed by library: each opens at its top, its own place and FIND, never another's.
                key(library) {
                    library.BrowserPanel(
                        visible = showOnline,
                        downloadFolder = downloadFolder,
                        onSaved = onSaved,
                        onUp = { openLibrary = null },
                        onClose = { downloadMode = false },
                        modifier = onlineModifier
                    )
                }
            }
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

/** The library's panes side by side, for a controller's ◀ ▶: the drives, the files (cards or list), the online pane. */
private enum class LibraryPane { DRIVES, FILES, ONLINE }
