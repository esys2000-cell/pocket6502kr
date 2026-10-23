package com.pocket6502.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.pocket6502.core.Pocket6502Constants
import com.pocket6502.core.settings.PreferencesManager
import com.pocket6502.input.AppleKeyboardFamily
import com.pocket6502.input.KeyboardCameraConfig
import com.pocket6502.input.ViewportKeyboardLayout
import com.pocket6502.input.ViewportKeyboardLayoutLoader
import kotlinx.coroutines.delay

/**
 * The on-screen keyboards beside the game and the game's own size: which
 * layout is in use for the machine's keyboard family, how each side's
 * keyboard is panned and zoomed, and the game viewport's scale. Each is
 * saved shortly after it stops changing.
 */
@Stable
class ScreenLayoutState internal constructor(
    /** Every layout, all families (the custom editor may show another family's). */
    val allLayouts: List<ViewportKeyboardLayout>,
    /** The layout in use for the current keyboard family. */
    val layout: ViewportKeyboardLayout,
    leftCamera: MutableState<KeyboardCameraConfig>,
    rightCamera: MutableState<KeyboardCameraConfig>,
    gameViewportScale: MutableState<Float>,
    gameViewportUnlocked: MutableState<Boolean>
) {
    var leftCamera by leftCamera
    var rightCamera by rightCamera
    var gameViewportScale by gameViewportScale
    /** Pinch-to-resize the game is on. */
    var gameViewportUnlocked by gameViewportUnlocked

    /** The layout for [family], else the one in use (the custom editor's keyboard). */
    fun layoutFor(family: AppleKeyboardFamily?): ViewportKeyboardLayout =
        family?.let { f -> allLayouts.firstOrNull { it.keyboardFamily == f } } ?: layout
}

@Composable
fun rememberScreenLayoutState(prefs: PreferencesManager, keyboardFamily: AppleKeyboardFamily): ScreenLayoutState {
    val context: Context = LocalContext.current
    val allLayouts = remember(context) { ViewportKeyboardLayoutLoader.catalog(context) }
    val familyLayouts = remember(allLayouts, keyboardFamily) {
        allLayouts.filter { it.keyboardFamily == keyboardFamily }
    }
    val defaultLayout = familyLayouts.firstOrNull() ?: allLayouts.first()
    val layoutId = remember(keyboardFamily) {
        prefs.viewportKeyboardLayoutId(keyboardFamily)
            ?.takeIf { id -> familyLayouts.any { it.id == id } }
            ?: defaultLayout.id
    }
    val layout = remember(familyLayouts, layoutId) {
        familyLayouts.firstOrNull { it.id == layoutId } ?: defaultLayout
    }
    LaunchedEffect(keyboardFamily, layoutId) {
        prefs.setViewportKeyboardLayoutId(keyboardFamily, layoutId)
    }

    // The original Apple //e layout keeps the camera keys it always had.
    fun cameraPrefix(side: String) = if (layoutId == "apple2e") side else "${layoutId}_$side"

    // Cameras belong to a layout: a new layout reads its own. The game's
    // size and the unlock stay as they are.
    val leftCamera = remember(layoutId) { mutableStateOf(prefs.loadCamera(cameraPrefix("left"), 0f)) }
    val rightCamera = remember(layoutId) { mutableStateOf(prefs.loadCamera(cameraPrefix("right"), 1f)) }
    val scale = remember { mutableStateOf(prefs.gameViewportScale) }
    val unlocked = remember { mutableStateOf(false) }
    val state = remember(allLayouts, layout, leftCamera, rightCamera) {
        ScreenLayoutState(allLayouts, layout, leftCamera, rightCamera, scale, unlocked)
    }

    // Saved after a short pause; not on the first value, which was just read.
    var leftLoaded by remember(layoutId) { mutableStateOf(false) }
    LaunchedEffect(layoutId, leftCamera.value) {
        if (!leftLoaded) { leftLoaded = true; return@LaunchedEffect }
        delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.saveCamera(cameraPrefix("left"), leftCamera.value)
    }
    var rightLoaded by remember(layoutId) { mutableStateOf(false) }
    LaunchedEffect(layoutId, rightCamera.value) {
        if (!rightLoaded) { rightLoaded = true; return@LaunchedEffect }
        delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.saveCamera(cameraPrefix("right"), rightCamera.value)
    }
    LaunchedEffect(scale.value) {
        delay(Pocket6502Constants.DEBOUNCE_SAVE_MS)
        prefs.gameViewportScale = scale.value
    }
    return state
}
