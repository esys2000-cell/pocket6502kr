@file:OptIn(ExperimentalFoundationApi::class)

package com.rainbowdev.pocket.online

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rainbowdev.pocket.design.components.landing
import com.rainbowdev.pocket.design.components.LocalFocusNet
import com.rainbowdev.pocket.design.components.remembersFocus
import com.rainbowdev.pocket.design.components.rowItem
import com.rainbowdev.pocket.design.components.focusRow
import com.rainbowdev.pocket.design.components.FocusRow
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.FindState
import com.rainbowdev.pocket.design.components.ConfirmDialog
import com.rainbowdev.pocket.design.components.FindBar
import com.rainbowdev.pocket.design.hints.hintTarget
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable
import com.rainbowdev.pocket.library.CloseButton
import com.rainbowdev.pocket.library.DownloadSaved
import com.rainbowdev.pocket.library.FastScrollThumb
import com.rainbowdev.pocket.library.FolderLanding
import com.rainbowdev.pocket.library.OnlineLibrary
import com.rainbowdev.pocket.media.DiskPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** [source]'s files, browsed and downloaded ([fetch]) into the disk folder: an app's [OnlineLibrary]. */
class OnlineBrowser<P : Any>(private val source: OnlineSource<P>, private val fetch: OnlineFetch) : OnlineLibrary {

    override val family = source.family

    override val sites = source.sites

    override suspend fun cleanupTemporaryFiles(context: Context) {
        withContext(Dispatchers.IO) { DownloadStaging(context.cacheDir).clear() }
    }

    @Composable
    override fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DiskPlace?,
        onSaved: (DownloadSaved) -> Unit,
        onUp: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier
    ) {
        val context = LocalContext.current
        // Kept while the panel is closed: the lists already read. Its downloads stop, and their rows clear, when it closes.
        val scope = rememberCoroutineScope()
        val listing = remember { OnlineListing(source, scope) }
        val downloads = remember {
            OnlineDownloads(
                siteName = source.sites.joinToString(" or "),
                fetch = fetch,
                saver = DownloadSaver(source.media),
                staging = DownloadStaging(context.cacheDir),
                scope = scope,
                clock = SystemClock::elapsedRealtime
            )
        }

        if (visible) {
            DisposableEffect(Unit) {
                onDispose {
                    downloads.close()
                    listing.stop()
                }
            }
            Browser(
                listing = listing,
                downloads = downloads,
                downloadFolder = downloadFolder,
                onSaved = onSaved,
                onUp = onUp,
                onClose = onClose,
                modifier = modifier
            )
            downloads.pendingReplace?.let { pending ->
                ConfirmDialog(
                    title = "REPLACE DISK FILE?",
                    message = "${pending.entry.name} is already in your folder.\n\n" +
                        "Download it again and replace it? Any changes saved to that disk will be lost.",
                    confirmLabel = "REPLACE",
                    onConfirm = downloads::confirmReplace,
                    onDismiss = downloads::cancelReplace
                )
            }
            downloads.pendingClash?.let { pending -> ClashDialog(pending, downloads::answerClash) }
        } else {
            Spacer(modifier = modifier)
        }
    }

    @Composable
    private fun Browser(
        listing: OnlineListing<P>,
        downloads: OnlineDownloads,
        downloadFolder: DiskPlace?,
        onSaved: (DownloadSaved) -> Unit,
        onUp: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val listState = rememberLazyListState()
        val keyboardController = LocalSoftwareKeyboardController.current

        // The places opened from the top, in order: the last is the one listed.
        var trail by remember { mutableStateOf<List<OnlineEntry.Place<P>>>(emptyList()) }
        val place = trail.lastOrNull()?.place ?: source.top
        var find by remember { mutableStateOf(FindState()) }

        // A controller: the row it's on goes with the place it opened, so once the new place has listed it
        // lands on its first entry, or, going up, on the folder it came out of (as a file manager does).
        val inputMode = LocalInputModeManager.current.inputMode
        val upRow = remember { FocusRequester() }
        val header = remember { FocusRow() }
        val entryFocus = remember { mutableMapOf<String, FocusRequester>() }
        fun entryFocus(entry: OnlineEntry<P>) = entryFocus.getOrPut(focusKey(entry)) { FocusRequester() }
        // Opened, it lands on the top place's first entry too, not on FIND. Each landing waits for a
        // listing opened after it was asked: one kept from the last time the browser was open is stale.
        var landing by remember { mutableStateOf<Landing<P>?>(Landing(source.top, listing.opens, FolderLanding.Inside)) }
        // While the place it asked for lists (the network may take seconds), the row pressed goes with
        // the list: the focus waits on the header (FIND), not on nothing.
        fun holdWhileListing() {
            if (inputMode == InputMode.Keyboard) header.focusFirst()
        }
        fun open(entry: OnlineEntry.Place<P>) {
            landing = Landing(entry.place, listing.opens, FolderLanding.Inside)
            holdWhileListing()
            trail = trail + entry
        }
        fun up() {
            val left = trail.lastOrNull() ?: return onUp()
            trail = trail.dropLast(1)
            landing = Landing(trail.lastOrNull()?.place ?: source.top, listing.opens, FolderLanding.OutOf(focusKey(left)))
            holdWhileListing()
        }
        // Opened, the library's row pressed in ONLINE LIBRARIES went with that list: the header holds the
        // focus till the first place lists.
        // Announced to the screen's safety net (FocusNet), which waits for it. (Opening and leaving a
        // folder hold the focus on the header at once, so nothing is lost there.)
        val net = LocalFocusNet.current
        LaunchedEffect(Unit) {
            net.landing {
                withFrameNanos { }
                if (landing != null) holdWhileListing()
            }
        }
        // B in a subfolder goes up one, as ".." does; at the top it's the library's (back to ONLINE LIBRARIES).
        BackHandler(enabled = trail.isNotEmpty()) { up() }

        val downloadStates = downloads.states
        val entries = listing.entries
        val loading = listing.loading
        val errorMsg = listing.errorMsg

        // Running = everything between the tap and ✓ / ✕ except waiting for a slot.
        val activeDownloadCount = downloadStates.values.count { it.active && it !is DownloadState.Queued }
        val queuedDownloadCount = downloadStates.values.count { it is DownloadState.Queued }

        // A clock for WAITING…: it ticks only while a download is running.
        val nowMs by produceState(SystemClock.elapsedRealtime(), activeDownloadCount > 0) {
            while (activeDownloadCount > 0) {
                value = SystemClock.elapsedRealtime()
                delay(1_000)
            }
        }

        // FIND also matches the disks a finished zip was unpacked into: their
        // names are on its row.
        val displayedEntries = if (!find.filtering) entries else entries.filter { e ->
            val saved = (e as? OnlineEntry.File)?.let { downloadStates[it.url] as? DownloadState.Complete }?.saved
            val unpacked = (saved as? SavedDownload.Unpacked)?.disks.orEmpty()
            find.matches(listOfNotNull(e.name, (e as? OnlineEntry.File)?.shown) + unpacked.map { it.name })
        }

        LaunchedEffect(landing, listing.listed, listing.opens) {
            val to = landing ?: return@LaunchedEffect
            // Not until the place it opened has listed, read after it asked: till then the entries shown
            // are another place's, or this one's from before.
            if (listing.opens <= to.asked || listing.listed != to.place) return@LaunchedEffect
            landing = null
            if (inputMode != InputMode.Keyboard) return@LaunchedEffect
            withFrameNanos { }
            val target = to.how.pick(entries.map(::focusKey))?.let(entries::get)
            // Its row in the list: ".." is the first.
            val index = target?.let { entries.indexOf(it) + 1 }
            if (index != null && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
            // Else "..", else (an error, nothing listed) the header's first button.
            if (target == null || !entryFocus(target).requestFocus()) upRow.requestFocus() || header.focusFirst()
        }

        LaunchedEffect(place) {
            find = find.cleared()
            keyboardController?.hide()
            if (listState.layoutInfo.totalItemsCount > 0) {
                listState.scrollToItem(0)
            }
            listing.open(place)
        }

        Column(
            modifier = modifier
                .background(PocketTheme.colors.Background)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .focusRow(header),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FindBar(
                    find = find,
                    onChange = { find = it },
                    placeholder = "SEARCH THIS FOLDER",
                    shown = displayedEntries.size,
                    total = entries.size,
                    findModifier = Modifier.remembersFocus("find"),
                    row = header
                ) {
                    Text(
                        text = source.title,
                        color = PocketTheme.colors.PhosphorBright,
                        fontSize = 10.sp,
                        fontFamily = PocketTheme.fontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    if (activeDownloadCount > 0 || queuedDownloadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buildString {
                                if (activeDownloadCount > 0) append("$activeDownloadCount ACTIVE")
                                if (activeDownloadCount > 0 && queuedDownloadCount > 0) {
                                    append(" · ")
                                }
                                if (queuedDownloadCount > 0) append("$queuedDownloadCount QUEUED")
                            },
                            color = PocketTheme.colors.OnlineCountText,
                            fontSize = 9.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                CloseButton(modifier = Modifier.remembersFocus("close").rowItem(header), onClick = onClose)
            }

            if (trail.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = trail.joinToString("/", prefix = "/", postfix = "/") { it.name },
                    color = PocketTheme.colors.PhosphorMuted,
                    fontSize = 9.sp,
                    fontFamily = PocketTheme.fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Loading...",
                            color = PocketTheme.colors.PhosphorMuted,
                            fontSize = 13.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                }
                errorMsg != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Error: $errorMsg",
                            color = PocketTheme.colors.ErrorDark,
                            fontSize = 12.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                }
                else -> {
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Up a place, or from the top back to ONLINE LIBRARIES.
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(PocketTheme.colors.PanelRaised)
                                        .remembersFocus("up")
                                        .focusRequester(upRow)
                                        .phosphorClickable { up() }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "←",
                                        color = PocketTheme.colors.PhosphorDim,
                                        fontSize = 14.sp,
                                        fontFamily = PocketTheme.fontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        "..",
                                        color = PocketTheme.colors.PhosphorDim,
                                        fontSize = 13.sp,
                                        fontFamily = PocketTheme.fontFamily
                                    )
                                }
                            }
                            if (displayedEntries.isEmpty() && find.filtering) {
                                item {
                                    Text(
                                        text = "No name matches \"${find.needle}\"",
                                        color = PocketTheme.colors.PhosphorMuted,
                                        fontSize = 12.sp,
                                        fontFamily = PocketTheme.fontFamily,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 12.dp
                                        )
                                    )
                                }
                            }
                            // The ⬇ hint: the first file that hasn't been downloaded yet.
                            val files = displayedEntries.filterIsInstance<OnlineEntry.File>()
                            val hintUrl = files.firstOrNull { downloadStates[it.url] == null }?.url
                            // The ZIP KEPT hint: the first zip kept whole.
                            val zipKeptUrl = files.firstOrNull {
                                (downloadStates[it.url] as? DownloadState.Complete)?.saved is SavedDownload.ZipWithoutDisks
                            }?.url
                            items(displayedEntries) { entry ->
                                when (entry) {
                                    is OnlineEntry.Place -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(PocketTheme.colors.Panel)
                                                .remembersFocus(focusKey(entry))
                                                .focusRequester(entryFocus(entry))
                                                .phosphorClickable { open(entry) }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("📁", fontSize = 12.sp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = entry.name,
                                                color = PocketTheme.colors.PhosphorMuted,
                                                fontSize = 13.sp,
                                                fontFamily = PocketTheme.fontFamily,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .basicMarquee()
                                            )
                                        }
                                    }
                                    is OnlineEntry.File -> {
                                        DownloadRow(
                                            entry = entry,
                                            state = downloadStates[entry.url],
                                            nowMs = nowMs,
                                            focus = Modifier.remembersFocus(focusKey(entry)).focusRequester(entryFocus(entry)),
                                            hintHere = entry.url == hintUrl,
                                            zipKeptHintHere = entry.url == zipKeptUrl,
                                            onDownload = {
                                                downloadFolder?.let { folder ->
                                                    downloads.request(entry, folder, onSaved)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        FastScrollThumb(
                            state = listState,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }

    /**
     * REPLACE DISK FILES?: disks in a downloaded zip are already in the
     * folder. One question for the whole zip: REPLACE them all, SKIP
     * (keep the user's, save only the new ones) or CANCEL (save nothing).
     * A zip with no disk in it is saved whole, so then it's only REPLACE / CANCEL.
     */
    @Composable
    private fun ClashDialog(pending: OnlineDownloads.PendingClash, onAnswer: (ClashChoice) -> Unit) {
        val whole = pending.names == listOf(pending.entry.name)
        val names = pending.names
        ConfirmDialog(
            title = if (whole) "REPLACE DISK FILE?" else "REPLACE DISK FILES?",
            content = {
                Text(
                    text = when {
                        whole -> "${pending.entry.name} is already in your folder."
                        names.size == 1 -> "A disk in this zip is already in your folder:"
                        else -> "${names.size} of the disks in this zip are already in your folder:"
                    },
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily
                )
                if (!whole) {
                    Spacer(Modifier.height(6.dp))
                    // However many disks: the popup's middle scrolls, the buttons stay.
                    names.forEach { name ->
                        Text(
                            text = ZipUnpack.shortName(name, pending.entry.name),
                            color = PocketTheme.colors.PhosphorMuted,
                            fontFamily = PocketTheme.fontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (whole) {
                        "Download it again and replace it? Any changes saved to it will be lost."
                    } else {
                        "REPLACE overwrites your copies with the downloaded disks, and any changes saved to them are lost. " +
                            "SKIP keeps your copies and saves only the new disks."
                    },
                    color = PocketTheme.colors.PhosphorBright,
                    fontFamily = PocketTheme.fontFamily,
                    fontSize = 12.sp
                )
            },
            confirmLabel = "REPLACE",
            extraLabel = if (whole) null else "SKIP",
            onExtra = { onAnswer(ClashChoice.SKIP) },
            onConfirm = { onAnswer(ClashChoice.REPLACE) },
            onDismiss = { onAnswer(ClashChoice.CANCEL) }
        )
    }

    /**
     * One file in the list. Every step of a download looks different
     * from an untouched row: the icon is … from the tap until it's saved, the
     * right-hand word says what's happening (STARTING, QUEUED, CONNECTING,
     * 42% / 84 KB, WAITING…, SAVING), and a failed one says why under the name.
     */
    @Composable
    private fun DownloadRow(
        entry: OnlineEntry.File,
        state: DownloadState?,
        nowMs: Long,
        /** For a controller: on its ⬇, the one thing on the row it can press. */
        focus: Modifier,
        /** This row's ⬇ is where the download hint points. */
        hintHere: Boolean,
        /** This row's ZIP KEPT is where that hint points. */
        zipKeptHintHere: Boolean,
        onDownload: () -> Unit
    ) {
        val colors = PocketTheme.colors
        val isDone = state is DownloadState.Complete
        val isFailed = state is DownloadState.Failed
        val busy = state?.active == true
        val fraction = (state as? DownloadState.InProgress)?.fraction
        val label = DownloadText.label(state, nowMs)
        val stalled = label == "WAITING…"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .drawBehind {
                    drawRect(
                        when {
                            isDone -> colors.ActiveFill
                            isFailed -> colors.OnlineRowFailed
                            busy -> colors.OnlineRowQueued
                            else -> colors.Panel
                        }
                    )
                    if (fraction != null) {
                        drawRect(
                            color = colors.OnlineProgress,
                            size = Size(width = size.width * fraction, height = size.height)
                        )
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isDone -> "✓"
                        isFailed -> "✕"
                        busy -> "…"
                        else -> "⬇"
                    },
                    color = when {
                        isDone -> colors.Phosphor
                        isFailed -> colors.OnlineIconFailed
                        busy -> colors.PhosphorBright
                        else -> colors.PhosphorMuted
                    },
                    fontSize = 14.sp,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .hintTarget(OnlineHints.DOWNLOAD_TARGET, enabled = hintHere)
                        .then(focus)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            when {
                                isDone -> colors.OnlineIconDoneBg
                                isFailed -> colors.OnlineIconFailedBg
                                busy -> colors.OnlineIconQueuedBg
                                else -> colors.OnlineIconIdleBg
                            }
                        )
                        .phosphorClickable(enabled = state == null || isFailed, onClick = onDownload)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.shown,
                        color = colors.PhosphorBright,
                        fontSize = 12.sp,
                        fontFamily = PocketTheme.fontFamily,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    if (state is DownloadState.Failed) {
                        Text(
                            text = state.reason,
                            color = colors.OnlineIconFailed,
                            fontSize = 10.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                    val saved = (state as? DownloadState.Complete)?.let {
                        DownloadText.savedLines(it.saved, entry.name, source.media)
                    }
                    if (saved != null) {
                        // What went into the folder: one line per file, scrolling when long.
                        Text(
                            text = saved.heading,
                            color = colors.Phosphor,
                            fontSize = 10.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                        saved.items.forEach { item ->
                            Text(
                                text = "▸ $item",
                                color = colors.Phosphor,
                                fontSize = 10.sp,
                                fontFamily = PocketTheme.fontFamily,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                        }
                        if (saved.more > 0) {
                            Text(
                                text = "and ${saved.more} more",
                                color = colors.PhosphorMuted,
                                fontSize = 10.sp,
                                fontFamily = PocketTheme.fontFamily
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label ?: entry.name.substringAfterLast('.', "").uppercase(),
                    color = when {
                        isFailed -> colors.OnlineIconFailed
                        stalled -> colors.Warning
                        busy -> colors.PhosphorBright
                        else -> colors.PhosphorMuted
                    },
                    fontSize = 9.sp,
                    fontFamily = PocketTheme.fontFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.hintTarget(OnlineHints.ZIP_KEPT_TARGET, enabled = zipKeptHintHere)
                )
            }
        }
    }
}

/**
 * Where a controller lands ([how]: a folder's first entry, or the one it came
 * up out of, by [focusKey]) once [place] has listed, read by an open after
 * the [asked]th ([OnlineListing.opens]).
 */
private data class Landing<P>(val place: P, val asked: Int, val how: FolderLanding)

/** An entry's key for a controller's focus and the pane's memory: a folder by its name, a file by its address. */
private fun focusKey(entry: OnlineEntry<*>): String = when (entry) {
    is OnlineEntry.Place -> "place ${entry.name}"
    is OnlineEntry.File -> "file ${entry.url}"
}
