package com.rainbowdev.pocket.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.core.ModelFamily
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * ONLINE LIBRARIES, where the pane's button leads: a row for each of the
 * app's online libraries, its machine's name over the sites it downloads
 * from ("APPLE II" / "Asimov"), the [running] machine's first and marked
 * YOU'RE ON ([onlineLibrariesInOrder]). A tap opens that library's browser
 * ([onOpen]); ✕ closes ([onClose]).
 */
@Composable
internal fun OnlineLibraryList(
    libraries: List<OnlineLibrary>,
    running: ModelFamily?,
    onOpen: (OnlineLibrary) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier
) {
    val colors = PocketTheme.colors
    Column(modifier = modifier.background(colors.Background).padding(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = TITLE,
                color = colors.PhosphorBright,
                fontSize = 10.sp,
                fontFamily = PocketTheme.fontFamily,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            CloseButton(onClose)
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(onlineLibrariesInOrder(libraries, running)) { library ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.PanelRaised)
                        .border(1.dp, colors.BorderMuted, RoundedCornerShape(4.dp))
                        .phosphorClickable { onOpen(library) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = library.family.title,
                            color = colors.PhosphorBright,
                            fontSize = 13.sp,
                            fontFamily = PocketTheme.fontFamily,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = library.sites.joinToString(" · "),
                            color = colors.PhosphorMuted,
                            fontSize = 10.sp,
                            fontFamily = PocketTheme.fontFamily
                        )
                    }
                    if (library.family == running) {
                        Text(
                            text = "YOU'RE ON",
                            color = colors.Amber,
                            fontSize = 9.sp,
                            fontFamily = PocketTheme.fontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** ONLINE LIBRARIES: the pane's button, and the list's heading. */
const val ONLINE_LIBRARIES = "Online Libraries"

private val TITLE = ONLINE_LIBRARIES.uppercase()
