package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart

/** VIEW → VIEWPORT's pinch: from this much of full size up to full size. */
internal val VIEWPORT_SCALE_RANGE = 0.65f..1f

/** VIEW → VIEWPORT as the screen shows it. */
data class ViewportUi(
    /** The picture's size: 1 is as big as it goes (FIT), down to [VIEWPORT_SCALE_RANGE]'s start. */
    val scale: Float = 1f,
    /** VIEWPORT says EDIT: a pinch resizes the picture, with FIT and the padlock on it. Not kept. */
    val resizing: Boolean = false
)

/** Where the picture's size is kept between runs (the app's settings; a field in tests). */
interface ViewportStore {
    var gameViewportScale: Float
}

/**
 * VIEW → VIEWPORT and MAX VIEWPORT: the picture's size, shown ([shown]) and
 * kept ([store]), and whether it's being resized. A save state records the
 * size and puts it back ([restore]).
 */
class ViewportSettingsUi(
    private val shown: ScreenPart<ViewportUi>,
    private val store: ViewportStore
) {
    /** VIEWPORT: EDIT (pinch to resize) or LOCKED again. */
    fun toggleResizing() {
        shown.update { it.copy(resizing = !it.resizing) }
    }

    /** The padlock: LOCKED. */
    fun stopResizing() {
        shown.update { it.copy(resizing = false) }
    }

    /** A pinch while resizing: the picture [zoom] times its size, within [VIEWPORT_SCALE_RANGE]. Kept as it goes, so it survives the app closing mid-pinch. */
    fun pinch(zoom: Float) = setScale(shown.current.scale * zoom)

    /** FIT and MAX VIEWPORT: as big as it goes. */
    fun fit() = setScale(1f)

    /** A save state's size, put back as it loads. */
    fun restore(scale: Float) = setScale(scale)

    private fun setScale(scale: Float) {
        val size = scale.coerceIn(VIEWPORT_SCALE_RANGE)
        if (size == shown.current.scale) return
        shown.update { it.copy(scale = size) }
        store.gameViewportScale = size
    }

    companion object {
        /** What VIEWPORT shows at start: the kept size, locked. */
        fun shown(store: ViewportStore) = ViewportUi(scale = store.gameViewportScale)
    }
}
