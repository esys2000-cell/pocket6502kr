package com.pocket6502

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    lastPlayed: GameBookmark?,
    onLaunchBookmark: (GameBookmark) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            if (lastPlayed != null) {
                Box(
                    modifier = Modifier
                        .background(Color(0xDD0A1A0A), RoundedCornerShape(6.dp))
                        .border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(6.dp))
                        .clickable { onLaunchBookmark(lastPlayed) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "▶",
                            color = Pocket6502Colors.PhosphorBright,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            lastPlayed.name,
                            color = Pocket6502Colors.PhosphorBright,
                            fontFamily = Pocket6502FontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HomeButton(label = "LIBRARY", onClick = onOpenLibrary)
            HomeButton(label = "BOOKMARKS", onClick = onOpenBookmarks)
        }
    }
}

@Composable
private fun HomeButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color(0xFF0A2A0A), RoundedCornerShape(6.dp))
            .border(1.dp, Pocket6502Colors.Phosphor, RoundedCornerShape(6.dp))
            .phosphorClickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = Pocket6502Colors.Phosphor,
            fontFamily = Pocket6502FontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
