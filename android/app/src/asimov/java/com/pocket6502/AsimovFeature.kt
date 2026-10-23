@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable
import com.pocket6502.ui.components.ConfirmDialog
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
        val searchFocusRequester = remember { FocusRequester() }

        var currentUrl by remember { mutableStateOf(AsimovViewModel.BASE_URL) }
        var urlStack by remember { mutableStateOf<List<String>>(emptyList()) }
        var searchOpen by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var appliedFilter by remember { mutableStateOf("") }

        val downloadStates = viewModel.downloadStates
        val entries = viewModel.entries
        val loading = viewModel.loading
        val errorMsg = viewModel.errorMsg

        val activeDownloadCount = downloadStates.values.count { it is DownloadState.InProgress }
        val queuedDownloadCount = downloadStates.values.count { it is DownloadState.Queued }

        val displayedEntries = remember(entries, appliedFilter) {
            val needle = appliedFilter.trim()
            if (needle.isEmpty()) entries
            else entries.filter { it.name.contains(needle, ignoreCase = true) }
        }

        fun clearSearch() {
            searchQuery = ""
            appliedFilter = ""
            searchOpen = false
            keyboardController?.hide()
        }

        fun applyFilter() {
            appliedFilter = searchQuery.trim()
            keyboardController?.hide()
        }

        LaunchedEffect(currentUrl) {
            clearSearch()
            if (listState.layoutInfo.totalItemsCount > 0) {
                listState.scrollToItem(0)
            }
            viewModel.fetchListing(currentUrl)
        }

        LaunchedEffect(searchOpen) {
            if (searchOpen) {
                withFrameNanos { }
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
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
                if (searchOpen) {
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Pocket6502Colors.PhosphorBright,
                            fontSize = 12.sp,
                            fontFamily = Pocket6502FontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(Pocket6502Colors.Phosphor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { applyFilter() }),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .border(
                                1.dp,
                                Pocket6502Colors.PhosphorDim,
                                RoundedCornerShape(4.dp)
                            )
                            .background(Pocket6502Colors.AsimovSearchBg, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .focusRequester(searchFocusRequester),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "SEARCH…",
                                        color = Pocket6502Colors.PhosphorDim,
                                        fontSize = 11.sp,
                                        fontFamily = Pocket6502FontFamily
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "FILTER",
                        color = Pocket6502Colors.Phosphor,
                        fontSize = 9.sp,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Pocket6502Colors.AsimovFilterBg)
                            .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(4.dp))
                            .phosphorClickable { applyFilter() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "CLEAR",
                        color = Pocket6502Colors.AsimovClearText,
                        fontSize = 9.sp,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Pocket6502Colors.AsimovClearBg)
                            .border(1.dp, Pocket6502Colors.AsimovClearBorder, RoundedCornerShape(4.dp))
                            .phosphorClickable { clearSearch() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                } else {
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
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "FIND",
                        color = Pocket6502Colors.PhosphorMuted,
                        fontSize = 9.sp,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Pocket6502Colors.AsimovFindBg)
                            .border(1.dp, Pocket6502Colors.Divider, RoundedCornerShape(4.dp))
                            .phosphorClickable {
                                searchOpen = true
                                searchQuery = appliedFilter
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .semantics {
                                contentDescription = "Search"
                                role = Role.Button
                            }
                    )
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
            val filterHint = when {
                appliedFilter.isNotEmpty() ->
                    " · showing ${displayedEntries.size} of ${entries.size}"
                searchOpen -> " · filter not applied yet"
                else -> ""
            }
            if (pathSuffix.isNotEmpty() || filterHint.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        if (pathSuffix.isNotEmpty()) append("/$pathSuffix/")
                        append(filterHint)
                    },
                    color = if (appliedFilter.isNotEmpty()) {
                        Pocket6502Colors.Phosphor
                    } else {
                        Pocket6502Colors.PhosphorMuted
                    },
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
                            if (displayedEntries.isEmpty() && appliedFilter.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "No matches",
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
                            items(displayedEntries) { entry ->
                                val state = downloadStates[entry.url]
                                val isDone = state is DownloadState.Complete
                                val isQueued = state is DownloadState.Queued
                                val isFailed = state is DownloadState.Failed
                                val isDownloading = state is DownloadState.InProgress
                                val progress = (state as? DownloadState.InProgress)?.progress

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
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(4.dp))
                                            .drawBehind {
                                                drawRect(Pocket6502Colors.Panel)
                                                if (isDownloading && progress != null) {
                                                    drawRect(
                                                        color = Pocket6502Colors.AsimovProgress,
                                                        size = Size(
                                                            width = size.width * progress,
                                                            height = size.height
                                                        )
                                                    )
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    when {
                                                        isDone -> Pocket6502Colors.ActiveFill
                                                        isFailed -> Pocket6502Colors.AsimovRowFailed
                                                        isQueued -> Pocket6502Colors.AsimovRowQueued
                                                        isDownloading -> Color.Transparent
                                                        else -> Pocket6502Colors.Panel
                                                    }
                                                )
                                                .padding(horizontal = 6.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = when {
                                                    isDone -> "✓"
                                                    isFailed -> "✕"
                                                    isQueued -> "…"
                                                    else -> "⬇"
                                                },
                                                color = when {
                                                    isDone -> Pocket6502Colors.Phosphor
                                                    isFailed -> Pocket6502Colors.AsimovIconFailed
                                                    isQueued -> Pocket6502Colors.PhosphorDim
                                                    else -> Pocket6502Colors.PhosphorMuted
                                                },
                                                fontSize = 14.sp,
                                                fontFamily = Pocket6502FontFamily,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(
                                                        when {
                                                            isDone -> Pocket6502Colors.AsimovIconDoneBg
                                                            isFailed -> Pocket6502Colors.AsimovIconFailedBg
                                                            isQueued -> Pocket6502Colors.AsimovIconQueuedBg
                                                            else -> Pocket6502Colors.AsimovIconIdleBg
                                                        }
                                                    )
                                                    .phosphorClickable(
                                                        enabled = state == null ||
                                                            state is DownloadState.Failed
                                                    ) {
                                                        downloadFolder?.let { folder ->
                                                            viewModel.requestDownload(
                                                                entry, folder, onRefreshFolder
                                                            )
                                                        }
                                                    }
                                                    .padding(
                                                        horizontal = 8.dp,
                                                        vertical = 4.dp
                                                    )
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            val extension = entry.name
                                                .substringAfterLast('.', "")
                                                .lowercase()
                                            Text(
                                                text = entry.name.substringBeforeLast('.'),
                                                color = Pocket6502Colors.PhosphorBright,
                                                fontSize = 12.sp,
                                                fontFamily = Pocket6502FontFamily,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .basicMarquee()
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isQueued) {
                                                    "QUEUED"
                                                } else {
                                                    extension.uppercase()
                                                },
                                                color = if (isQueued) {
                                                    Pocket6502Colors.PhosphorDim
                                                } else {
                                                    Pocket6502Colors.PhosphorMuted
                                                },
                                                fontSize = 9.sp,
                                                fontFamily = Pocket6502FontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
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
}
