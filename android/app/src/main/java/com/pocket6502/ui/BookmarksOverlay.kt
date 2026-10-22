@file:OptIn(ExperimentalFoundationApi::class)

package com.pocket6502.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocket6502.disk.GameBookmark
import com.pocket6502.disk.SaveStateDiskExporter
import com.pocket6502.ui.components.ConfirmDialog
import com.pocket6502.ui.components.blockTouchesBehind
import com.pocket6502.ui.theme.Pocket6502Colors
import com.pocket6502.ui.theme.Pocket6502FontFamily
import com.pocket6502.ui.theme.phosphorClickable

@Composable
fun BookmarksOverlay(
    bookmarks: List<GameBookmark>,
    onLaunch: (GameBookmark) -> Unit,
    onExportDisks: (GameBookmark) -> Unit,
    onDelete: (GameBookmark) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<GameBookmark?>(null) }
    val selectedBookmark = bookmarks.firstOrNull { it.id == selectedId }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Pocket6502Colors.Background)
            .blockTouchesBehind()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "SAVE STATES",
                    color = Pocket6502Colors.PhosphorBright,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "CLOSE",
                    color = Pocket6502Colors.Phosphor,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Pocket6502Colors.DarkPanel, RoundedCornerShape(4.dp))
                        .border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(4.dp))
                        .phosphorClickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            if (bookmarks.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No save states yet.\nSave from the GAME menu while playing.",
                        color = Pocket6502Colors.PhosphorDim,
                        fontFamily = Pocket6502FontFamily,
                        fontSize = 11.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(bookmarks, key = { it.id }) { bookmark ->
                        val isSelected = selectedId == bookmark.id
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) Pocket6502Colors.ActiveFill else Pocket6502Colors.DarkPanelDeep
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) Pocket6502Colors.Phosphor else Pocket6502Colors.Border,
                                    RoundedCornerShape(6.dp)
                                )
                                .phosphorClickable {
                                    selectedId = if (isSelected) null else bookmark.id
                                }
                                .padding(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BookmarkThumbnail(
                                    thumbnailPath = bookmark.thumbnailPath,
                                    modifier = Modifier
                                        .width(100.dp)
                                        .aspectRatio(280f / 192f)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        bookmarkTimeLabel(bookmark),
                                        color = if (isSelected) Pocket6502Colors.PhosphorBright
                                        else Pocket6502Colors.Phosphor,
                                        fontFamily = Pocket6502FontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    // The game that was running; the drives below
                                    // can hold another game's disk swapped in.
                                    if (bookmark.bootDisk != null) {
                                        Text(
                                            bookmark.gameDisplayName,
                                            color = Pocket6502Colors.PhosphorMuted,
                                            fontFamily = Pocket6502FontFamily,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                        )
                                        if (bookmark.noDisksInDrives) {
                                            Text(
                                                "No disks in the drives",
                                                color = Pocket6502Colors.PhosphorDim,
                                                fontFamily = Pocket6502FontFamily,
                                                fontSize = 9.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (bookmark.hasDisk1) {
                                        Text(
                                            "D1: ${bookmark.diskName}",
                                            color = Pocket6502Colors.PhosphorDim,
                                            fontFamily = Pocket6502FontFamily,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                        )
                                    }
                                    bookmark.disk2Name?.let { d2 ->
                                        Text(
                                            "D2: $d2",
                                            color = Pocket6502Colors.PhosphorDim,
                                            fontFamily = Pocket6502FontFamily,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                        )
                                    }
                                    bookmark.hdName?.let { hd ->
                                        Text(
                                            "HD: $hd",
                                            color = Pocket6502Colors.PhosphorDim,
                                            fontFamily = Pocket6502FontFamily,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BookmarkAction("RESUME", selectedBookmark != null, {
                    selectedBookmark?.let { onLaunch(it) }
                }, Modifier.weight(1f))
                BookmarkAction(
                    "EXPORT DISKS",
                    selectedBookmark != null && SaveStateDiskExporter.canExport(selectedBookmark),
                    { selectedBookmark?.let { onExportDisks(it) } },
                    Modifier.weight(1f)
                )
                BookmarkAction("DELETE", selectedBookmark != null, {
                    pendingDelete = selectedBookmark
                }, Modifier.weight(1f))
            }
        }
    }

    pendingDelete?.let { bookmark ->
        DeleteStateDialog(
            bookmark = bookmark,
            onConfirm = {
                pendingDelete = null
                selectedId = null
                onDelete(bookmark)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
internal fun BookmarkThumbnail(
    thumbnailPath: String?,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(thumbnailPath) {
        thumbnailPath?.let { path ->
            try { BitmapFactory.decodeFile(path) } catch (_: Exception) { null }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Pocket6502Colors.DarkSurface)
            .border(1.dp, Pocket6502Colors.Border, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Save state screenshot",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                "NO\nPREVIEW",
                color = Pocket6502Colors.PhosphorDim,
                fontFamily = Pocket6502FontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
private fun DeleteStateDialog(
    bookmark: GameBookmark,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        title = "DELETE SAVE STATE?",
        content = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                BookmarkThumbnail(
                    thumbnailPath = bookmark.thumbnailPath,
                    modifier = Modifier
                        .width(180.dp)
                        .aspectRatio(280f / 192f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "${bookmarkTimeLabel(bookmark)} · ${bookmark.gameDisplayName}",
                    color = Pocket6502Colors.PhosphorDim,
                    fontFamily = Pocket6502FontFamily,
                    fontSize = 10.sp
                )
            }
        },
        confirmLabel = "DELETE",
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

@Composable
private fun BookmarkAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(5.dp))
            .background(
                if (enabled) Pocket6502Colors.PanelRaised else Pocket6502Colors.DarkSurface
            )
            .border(
                1.dp,
                if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.Divider,
                RoundedCornerShape(5.dp)
            )
            .then(
                if (enabled) Modifier.phosphorClickable(onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (enabled) Pocket6502Colors.Phosphor else Pocket6502Colors.PhosphorDim,
            fontFamily = Pocket6502FontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * The date shown for a save state: when it was saved, which never changes
 * (the list is ordered by when each state was last played). States made
 * before save times were recorded show their last-played time instead,
 * labelled as such, so the label is never wrong.
 */
private fun bookmarkTimeLabel(bookmark: GameBookmark): String {
    val saved = bookmark.createdAt
    val (prefix, time) = if (saved != null) "Saved" to saved else "Played" to bookmark.lastPlayed
    val text = formatBookmarkTime(time)
    return "$prefix ${if (text == "Just now") "just now" else text}"
}

private fun formatBookmarkTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3600_000L -> "${diff / 60_000L}m ago"
        diff < 86400_000L -> "${diff / 3600_000L}h ago"
        diff < 604800_000L -> "${diff / 86400_000L}d ago"
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
            .format(java.util.Date(timestamp))
    }
}
