package com.pocket6502

import android.content.Context
import androidx.compose.foundation.background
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder

object AsimovFeature {
    private const val BASE_URL = "https://mirrors.apple2.org.za/ftp.apple.asimov.net/images/"
    private const val TEMPORARY_FILE_PREFIX = "asimov_download_"
    private const val TEMPORARY_FILE_SUFFIX = ".part"

    suspend fun cleanupTemporaryFiles(context: Context) {
        withContext(Dispatchers.IO) {
            context.cacheDir.listFiles()
                ?.filter {
                    it.name.startsWith(TEMPORARY_FILE_PREFIX) &&
                        it.name.endsWith(TEMPORARY_FILE_SUFFIX)
                }
                ?.forEach { it.delete() }
        }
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
        val downloadScope = rememberCoroutineScope()
        val downloadProgress = remember { mutableStateMapOf<String, Float>() }
        val downloadSemaphore = remember { Semaphore(3) }

        fun startDownload(entry: AsimovEntry) {
            val targetFolder = downloadFolder ?: return
            val key = entry.url
            val existingProgress = downloadProgress[key]
            if (
                existingProgress != null &&
                (existingProgress == -2f || existingProgress in 0f..0.99f)
            ) {
                return
            }

            downloadProgress[key] = -2f
            downloadScope.launch {
                var outputDocument: DocumentFile? = null
                val temporaryFile = File(
                    context.cacheDir,
                    "$TEMPORARY_FILE_PREFIX${key.hashCode()}_${System.nanoTime()}$TEMPORARY_FILE_SUFFIX"
                )
                try {
                    downloadSemaphore.withPermit {
                        downloadProgress[key] = 0f
                        withContext(Dispatchers.IO) {
                            val connection = URL(entry.url).openConnection() as HttpURLConnection
                            connection.connectTimeout = 10000
                            connection.readTimeout = 30000
                            try {
                                connection.connect()
                                if (connection.responseCode !in 200..299) {
                                    throw Exception("HTTP ${connection.responseCode}")
                                }

                                val totalBytes = connection.contentLengthLong
                                connection.inputStream.use { input ->
                                    FileOutputStream(temporaryFile).use { output ->
                                        val buffer = ByteArray(32 * 1024)
                                        var totalRead = 0L
                                        var lastReportedProgress = 0f
                                        while (true) {
                                            val bytesRead = input.read(buffer)
                                            if (bytesRead < 0) break
                                            output.write(buffer, 0, bytesRead)
                                            totalRead += bytesRead

                                            if (totalBytes > 0) {
                                                val progress = (totalRead.toFloat() / totalBytes)
                                                    .coerceIn(0f, 0.99f)
                                                if (progress - lastReportedProgress >= 0.01f) {
                                                    lastReportedProgress = progress
                                                    withContext(Dispatchers.Main) {
                                                        downloadProgress[key] = progress
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } finally {
                                connection.disconnect()
                            }

                            outputDocument = targetFolder.createFile(
                                "application/octet-stream",
                                entry.name
                            ) ?: throw Exception("Cannot create ${entry.name}")
                            val outputStream = context.contentResolver
                                .openOutputStream(outputDocument!!.uri)
                                ?: throw Exception("Cannot open ${entry.name}")
                            temporaryFile.inputStream().use { input ->
                                outputStream.use { output -> input.copyTo(output) }
                            }
                        }
                    }

                    downloadProgress[key] = 1f
                    onRefreshFolder()
                } catch (e: CancellationException) {
                    outputDocument?.delete()
                    downloadProgress.remove(key)
                    throw e
                } catch (_: Exception) {
                    outputDocument?.delete()
                    downloadProgress[key] = -1f
                } finally {
                    temporaryFile.delete()
                }
            }
        }

        if (visible) {
            AsimovBrowser(
                downloadProgress = downloadProgress,
                onDownload = ::startDownload,
                onClose = onClose,
                modifier = modifier
            )
        } else {
            Spacer(modifier = modifier)
        }
    }

    private data class AsimovEntry(
        val name: String,
        val isDirectory: Boolean,
        val url: String
    )

    @Composable
    private fun AsimovBrowser(
        downloadProgress: Map<String, Float>,
        onDownload: (AsimovEntry) -> Unit,
        onClose: () -> Unit,
        modifier: Modifier = Modifier
    ) {
        val scope = rememberCoroutineScope()
        val listState = rememberLazyListState()
        val keyboardController = LocalSoftwareKeyboardController.current
        val searchFocusRequester = remember { FocusRequester() }

        var currentUrl by remember { mutableStateOf(BASE_URL) }
        var urlStack by remember { mutableStateOf<List<String>>(emptyList()) }
        var entries by remember { mutableStateOf<List<AsimovEntry>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        var searchOpen by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var appliedFilter by remember { mutableStateOf("") }
        val activeDownloadCount = downloadProgress.values.count { it in 0f..0.99f }
        val queuedDownloadCount = downloadProgress.values.count { it == -2f }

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

        fun fetchListing(url: String) {
            loading = true
            errorMsg = null
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val connection = URL(url).openConnection() as HttpURLConnection
                        connection.connectTimeout = 10000
                        connection.readTimeout = 15000
                        try {
                            connection.inputStream.bufferedReader().readText()
                        } finally {
                            connection.disconnect()
                        }
                    }
                    val diskExtensions = setOf(
                        "dsk", "do", "po", "nib", "woz", "2mg", "hdv", "zip", "gz"
                    )
                    val linkRegex = Regex(
                        """<a\s+href="([^"?]+)"[^>]*>""",
                        RegexOption.IGNORE_CASE
                    )
                    entries = linkRegex.findAll(result).mapNotNull { match ->
                        val href = match.groupValues[1]
                        if (
                            href == "../" ||
                            href.startsWith("/") ||
                            href.startsWith("http")
                        ) {
                            return@mapNotNull null
                        }
                        val isDirectory = href.endsWith("/")
                        val name = URLDecoder.decode(href.trimEnd('/'), "UTF-8")
                        if (!isDirectory) {
                            val extension = name.substringAfterLast('.', "").lowercase()
                            if (extension !in diskExtensions) return@mapNotNull null
                        }
                        AsimovEntry(name, isDirectory, url + href)
                    }.toList().sortedWith(
                        compareBy({ !it.isDirectory }, { it.name.lowercase() })
                    )
                    loading = false
                } catch (e: Exception) {
                    errorMsg = e.message ?: "Network error"
                    loading = false
                }
            }
        }

        LaunchedEffect(currentUrl) {
            clearSearch()
            if (listState.layoutInfo.totalItemsCount > 0) {
                listState.scrollToItem(0)
            }
            fetchListing(currentUrl)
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
                            .background(Color(0xFF040C06), RoundedCornerShape(4.dp))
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
                            .background(Color(0xFF0A2812))
                            .border(1.dp, Pocket6502Colors.PhosphorDim, RoundedCornerShape(4.dp))
                            .phosphorClickable { applyFilter() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "CLEAR",
                        color = Color(0xFFDCB450),
                        fontSize = 9.sp,
                        fontFamily = Pocket6502FontFamily,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1E1408))
                            .border(1.dp, Color(0xFF64501E), RoundedCornerShape(4.dp))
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
                            color = Color(0xFF88AA88),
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
                            .background(Color(0xFF0A1A2A))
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
                    color = Color(0xFFAA4444),
                    fontSize = 18.sp,
                    fontFamily = Pocket6502FontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2A1A1A))
                        .phosphorClickable(onClick = onClose)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            val pathSuffix = currentUrl.removePrefix(BASE_URL).trimEnd('/')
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
                            color = Color(0xFFAA4444),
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
                                val progress = downloadProgress[entry.url]
                                val isDone = progress != null && progress >= 1f
                                val isQueued = progress == -2f
                                val isFailed = progress == -1f
                                val isDownloading =
                                    progress != null && progress in 0f..0.99f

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
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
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
                                                        color = Color(0xFF2E7D4F),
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
                                                        isFailed -> Color(0xFF2A1616)
                                                        isQueued -> Color(0xFF161E2A)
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
                                                    isFailed -> Color(0xFFAA3333)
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
                                                            isDone -> Color(0xFF0A1A0A)
                                                            isFailed -> Color(0xFF1A0A0A)
                                                            isQueued -> Color(0xFF0A1020)
                                                            else -> Color(0xFF0A1A2A)
                                                        }
                                                    )
                                                    .phosphorClickable(
                                                        enabled = progress == null || isFailed
                                                    ) {
                                                        onDownload(entry)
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
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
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
