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
import com.rainbowdev.pocket.design.components.landing
import com.rainbowdev.pocket.design.components.LocalFocusNet
import com.rainbowdev.pocket.design.components.remembersFocus
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rainbowdev.pocket.design.theme.PocketTheme
import com.rainbowdev.pocket.design.theme.phosphorClickable

/**
 * ONLINE LIBRARIES, where the pane's button leads: a row for each of the
 * app's online libraries, in its order, the same on every machine, its
 * machine's name over the sites it downloads from ("APPLE II" / "Asimov").
 * A tap opens that library's browser ([onOpen]); ✕ closes ([onClose]).
 * A controller lands on [focusOn]'s row as it shows (the library just left),
 * else the first library's, never on ✕.
 */
@Composable
internal fun OnlineLibraryList(
    libraries: List<OnlineLibrary>,
    focusOn: OnlineLibrary?,
    onOpen: (OnlineLibrary) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier
) {
    val colors = PocketTheme.colors
    val rows = remember { mutableMapOf<OnlineLibrary, FocusRequester>() }
    fun row(library: OnlineLibrary) = rows.getOrPut(library) { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    // Announced to the screen's safety net (FocusNet): what was pressed to get here went with what was here.
    val net = LocalFocusNet.current
    LaunchedEffect(Unit) {
        val to = focusOn?.takeIf { it in libraries } ?: libraries.firstOrNull() ?: return@LaunchedEffect
        if (inputMode == InputMode.Keyboard) {
            net.landing {
                withFrameNanos { }
                row(to).requestFocus()
            }
        }
    }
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
            CloseButton(modifier = Modifier.remembersFocus("close"), onClick = onClose)
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(libraries) { library ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.PanelRaised)
                        .border(1.dp, colors.BorderMuted, RoundedCornerShape(4.dp))
                        .remembersFocus("library ${library.family.title}")
                        .focusRequester(row(library))
                        .phosphorClickable { onOpen(library) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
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
                }
            }
        }
    }
}

/** ONLINE LIBRARIES: the pane's button, and the list's heading. */
const val ONLINE_LIBRARIES = "Online Libraries"

private val TITLE = ONLINE_LIBRARIES.uppercase()
