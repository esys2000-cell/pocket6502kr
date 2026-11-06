@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.delay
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.pocket6502.hints.HintTarget
import com.pocket6502.hints.hintTarget
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import com.pocket6502.ui.components.ConfirmDialog
import com.pocket6502.core.FindState
import com.pocket6502.ui.components.FindBar
import com.pocket6502.disk.FastScrollThumb
import com.pocket6502.disk.LibraryButton

object AsimovFeature {

    suspend fun cleanupTemporaryFiles(context: Context) {
        AsimovViewModel.cleanupTemporaryFiles(context)
    }

    @Composable
    fun LaunchButton(
        hasDiskFolder: Boolean,
        onOpen: () -> Unit,
        onRequireFolder: () -> Unit
    ) {
        LibraryButton(
            if (hasDiskFolder) "Asimov Library" else "Asimov Library · Set Folder"
        ) {
            if (hasDiskFolder) onOpen() else onRequireFolder()
        }
    }

    @Composable
    fun BrowserPanel(
        visible: Boolean,
        downloadFolder: DocumentFile?,
        onRefreshFolder: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val context = LocalContext.current
        val viewModel = remember { AsimovViewModel(context) }

        if (visible) {
            DisposableEffect(Unit) {
                viewModel.ensureActive()
                onDispose { viewModel.cancel() }
            }
            AsimovBrowser(
                viewModel = viewModel,
                downloadFolder = downloadFolder,
                onRefreshFolder = onRefreshFolder,
                onClose = onClose,
                modifier = modifier
            )
            viewModel.pendingReplace?.let { pending ->
                ConfirmDialog(
                    title = "REPLACE DISK FILE?",
                    message = "${pending.entry.name} is already in your folder.\n\n" +
                        "Download it again and replace it? Any changes saved to that disk will be lost.",
                    confirmLabel = "REPLACE",
                    onConfirm = viewModel::confirmReplace,
                    onDismiss = viewModel::cancelReplace
                )
            }
            viewModel.pendingClash?.let { pending -> ClashDialog(pending, viewModel::answerClash) }
        } else {
            Spacer(modifier = modifier)
        }
    }

    @Composable
    private fun AsimovBrowser(
        viewModel: AsimovViewModel,
        downloadFolder: DocumentFile?,
        onRefreshFolder: () -> Unit,
        onClose: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val listState = rememberLazyListState()
        val keyboardController = LocalSoftwareKeyboardController.current

        var currentUrl by remember { mutableStateOf(AsimovViewModel.BASE_URL) }
        var urlStack by remember { mutableStateOf<List<String>>(emptyList()) }
        var find by remember { mutableStateOf(FindState()) }

        val downloadStates = viewModel.downloadStates
        val entries = viewModel.entries
        val loading = viewModel.loading
        val errorMsg = viewModel.errorMsg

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
            val saved = (downloadStates[e.url] as? DownloadState.Complete)?.saved
            val unpacked = (saved as? SavedDownload.Unpacked)?.disks.orEmpty()
            find.matches(listOf(e.name) + unpacked.map { it.name })
        }

        LaunchedEffect(currentUrl) {
            find = find.cleared()
            keyboardController?.hide()
            if (listState.layoutInfo.totalItemsCount > 0) {
                listState.scrollToItem(0)
            }
            viewModel.fetchListing(currentUrl)
        }

        Column(
            modifier = modifier
                .background(Pocket6502Colors.Background)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FindBar(
                    find = find,
                    onChange = { find = it },
                    placeholder = "SEARCH THIS FOLDER",
                    shown = displayedEntries.size,
                    total = entries.size
                ) {
                    Text(
                        text = "ASIMOV",
                        color = Pocket6502Colors.PhosphorBright,
                        fontSize = 10.sp,
                        fontFamily = Pocket6502FontFamily,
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
                            color = Pocket6502Colors.AsimovCountText,
                            fontSize = 9.sp,
                            fontFamily = Pocket6502FontFamily
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "✕",
                    color = Pocket6502Colors.ErrorDark,
                    fontSize = 18.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Pocket6502Colors.ErrorPanelBg)
                        .phosphorClickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            val pathSuffix = currentUrl.removePrefix(AsimovViewModel.BASE_URL).trimEnd('/')
            if (pathSuffix.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "/$pathSuffix/",
                    color = Pocket6502Colors.PhosphorMuted,
                    fontSize = 9.sp,
                    fontFamily = Pocket6502FontFamily,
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
                            color = Pocket6502Colors.PhosphorMuted,
                            fontSize = 13.sp,
                            fontFamily = Pocket6502FontFamily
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
                            color = Pocket6502Colors.ErrorDark,
                            fontSize = 12.sp,
                            fontFamily = Pocket6502FontFamily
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
                            if (urlStack.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Pocket6502Colors.PanelRaised)
                                            .phosphorClickable {
                                                currentUrl = urlStack.last()
                                                urlStack = urlStack.dropLast(1)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "←",
                                            color = Pocket6502Colors.PhosphorDim,
                                            fontSize = 14.sp,
                                            fontFamily = Pocket6502FontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            "..",
                                            color = Pocket6502Colors.PhosphorDim,
                                            fontSize = 13.sp,
                                            fontFamily = Pocket6502FontFamily
                                        )
                                    }
                                }
                            }
                            if (displayedEntries.isEmpty() && find.filtering) {
                                item {
                                    Text(
                                        text = "No name matches \"${find.needle}\"",
                                        color = Pocket6502Colors.PhosphorMuted,
                                        fontSize = 12.sp,
                                        fontFamily = Pocket6502FontFamily,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp,
                                            vertical = 12.dp
                                        )
                                    )
                                }
                            }
                            // The ⬇ hint: the first file that hasn't been downloaded yet.
                            val hintUrl = displayedEntries.firstOrNull {
                                !it.isDirectory && downloadStates[it.url] == null
                            }?.url
                            // The ZIP KEPT hint: the first zip kept whole.
                            val zipKeptUrl = displayedEntries.firstOrNull {
                                (downloadStates[it.url] as? DownloadState.Complete)?.saved is SavedDownload.ZipWithoutDisks
                            }?.url
                            items(displayedEntries) { entry ->
                                val state = downloadStates[entry.url]

                                if (entry.isDirectory) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Pocket6502Colors.Panel)
                                            .phosphorClickable {
                                                urlStack = urlStack + currentUrl
                                                currentUrl = entry.url
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("📁", fontSize = 12.sp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = entry.name,
                                            color = Pocket6502Colors.PhosphorMuted,
                                            fontSize = 13.sp,
                                            fontFamily = Pocket6502FontFamily,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .weight(1f)
                                                .basicMarquee()
                                        )
                                    }
                                } else {
                                    DownloadRow(
                                        entry = entry,
                                        state = state,
                                        nowMs = nowMs,
                                        hintHere = entry.url == hintUrl,
                                        zipKeptHintHere = entry.url == zipKeptUrl,
                                        onDownload = {
                                            downloadFolder?.let { folder ->
                                                viewModel.requestDownload(entry, folder, onRefreshFolder)
                                            }
                                        }
                                    )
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
    private fun ClashDialog(pending: AsimovViewModel.PendingClash, onAnswer: (ClashChoice) -> Unit) {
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
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily
                )
                if (!whole) {
                    Spacer(Modifier.height(6.dp))
                    // However many disks: the popup's middle scrolls, the buttons stay.
                    names.forEach { name ->
                        Text(
                            text = ZipUnpack.shortName(name, pending.entry.name),
                            color = Pocket6502Colors.PhosphorMuted,
                            fontFamily = Pocket6502FontFamily,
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
                        "REPLACE puts the downloaded disks over yours: any changes saved to them are lost. " +
                            "SKIP keeps yours and saves only the new ones."
                    },
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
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
     * One file in the Asimov list. Every step of a download looks different
     * from an untouched row: the icon is … from the tap until it's saved, the
     * right-hand word says what's happening (STARTING, QUEUED, CONNECTING,
     * 42% / 84 KB, WAITING…, SAVING), and a failed one says why under the name.
     */
    @Composable
    private fun DownloadRow(
        entry: AsimovEntry,
        state: DownloadState?,
        nowMs: Long,
        /** This row's ⬇ is where the download hint points. */
        hintHere: Boolean,
        /** This row's ZIP KEPT is where that hint points. */
        zipKeptHintHere: Boolean,
        onDownload: () -> Unit
    ) {
        val isDone = state is DownloadState.Complete
        val isFailed = state is DownloadState.Failed
        val busy = state?.active == true
        val fraction = (state as? DownloadState.InProgress)?.fraction
        val label = AsimovDownloadText.label(state, nowMs)
        val stalled = label == "WAITING…"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .drawBehind {
                    drawRect(
                        when {
                            isDone -> Pocket6502Colors.ActiveFill
                            isFailed -> Pocket6502Colors.AsimovRowFailed
                            busy -> Pocket6502Colors.AsimovRowQueued
                            else -> Pocket6502Colors.Panel
                        }
                    )
                    if (fraction != null) {
                        drawRect(
                            color = Pocket6502Colors.AsimovProgress,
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
                        isDone -> Pocket6502Colors.Phosphor
                        isFailed -> Pocket6502Colors.AsimovIconFailed
                        busy -> Pocket6502Colors.PhosphorBright
                        else -> Pocket6502Colors.PhosphorMuted
                    },
                    fontSize = 14.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .hintTarget(HintTarget.ASIMOV_DOWNLOAD, enabled = hintHere)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            when {
                                isDone -> Pocket6502Colors.AsimovIconDoneBg
                                isFailed -> Pocket6502Colors.AsimovIconFailedBg
                                busy -> Pocket6502Colors.AsimovIconQueuedBg
                                else -> Pocket6502Colors.AsimovIconIdleBg
                            }
                        )
                        .phosphorClickable(enabled = state == null || isFailed, onClick = onDownload)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name.substringBeforeLast('.'),
                        color = Pocket6502Colors.PhosphorBright,
                        fontSize = 12.sp,
                        fontFamily = Pocket6502FontFamily,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    if (state is DownloadState.Failed) {
                        Text(
                            text = state.reason,
                            color = Pocket6502Colors.AsimovIconFailed,
                            fontSize = 10.sp,
                            fontFamily = Pocket6502FontFamily
                        )
                    }
                    val saved = (state as? DownloadState.Complete)?.let {
                        AsimovDownloadText.savedLines(it.saved, entry.name)
                    }
                    if (saved != null) {
                        // What went into the folder: one line per file, scrolling when long.
                        Text(
                            text = saved.heading,
                            color = Pocket6502Colors.Phosphor,
                            fontSize = 10.sp,
                            fontFamily = Pocket6502FontFamily
                        )
                        saved.items.forEach { item ->
                            Text(
                                text = "▸ $item",
                                color = Pocket6502Colors.Phosphor,
                                fontSize = 10.sp,
                                fontFamily = Pocket6502FontFamily,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                        }
                        if (saved.more > 0) {
                            Text(
                                text = "and ${saved.more} more",
                                color = Pocket6502Colors.PhosphorMuted,
                                fontSize = 10.sp,
                                fontFamily = Pocket6502FontFamily
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label ?: entry.name.substringAfterLast('.', "").uppercase(),
                    color = when {
                        isFailed -> Pocket6502Colors.AsimovIconFailed
                        stalled -> Pocket6502Colors.Warning
                        busy -> Pocket6502Colors.PhosphorBright
                        else -> Pocket6502Colors.PhosphorMuted
                    },
                    fontSize = 9.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.hintTarget(HintTarget.ASIMOV_ZIP_KEPT, enabled = zipKeptHintHere)
                )
            }
        }
    }
}
