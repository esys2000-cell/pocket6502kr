package com.pocket6502.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.settings.PreferencesManager
import kotlinx.coroutines.delay

/** The game picture's size (VIEW → VIEWPORT: pinch to resize), saved shortly after it stops changing. */
@Stable
class GameViewportState internal constructor(
    gameViewportScale: MutableState<Float>,
    gameViewportUnlocked: MutableState<Boolean>
) {
    var gameViewportScale by gameViewportScale
    /** Pinch-to-resize the game is on. */
    var gameViewportUnlocked by gameViewportUnlocked
}

@Composable
fun rememberGameViewportState(prefs: PreferencesManager): GameViewportState {
    val scale = remember { mutableStateOf(prefs.gameViewportScale) }
    val unlocked = remember { mutableStateOf(false) }
    val state = remember { GameViewportState(scale, unlocked) }
    LaunchedEffect(scale.value) {
        delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.gameViewportScale = scale.value
    }
    return state
}
