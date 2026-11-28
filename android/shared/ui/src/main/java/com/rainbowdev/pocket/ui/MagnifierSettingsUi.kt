package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart

/** The lens's zooms, smallest first: its − and + step through them. */
enum class LensZoom(val times: Float, val label: String) {
    X1_5(1.5f, "1.5×"),
    X2(2f, "2×"),
    X2_5(2.5f, "2.5×"),
    X3(3f, "3×"),
    X3_5(3.5f, "3.5×"),
    X4(4f, "4×");

    /** The next zoom up; the biggest stays itself. */
    val bigger: LensZoom get() = entries.getOrElse(ordinal + 1) { this }

    /** The next zoom down; the smallest stays itself. */
    val smaller: LensZoom get() = entries.getOrElse(ordinal - 1) { this }

    companion object {
        /** How the lens first comes up. */
        val DEFAULT = X2
    }
}

/**
 * Where the lens is: how far it has travelled along the picture, [across]
 * (0 at the left, 1 at the right) and [down] (0 at the top, 1 at the
 * bottom). Kept as travel, not pixels, so it stays put when the picture's
 * size changes (VIEWPORT, the keyboard).
 */
data class LensPlace(val across: Float, val down: Float) {
    companion object {
        /** Where the lens first comes up. */
        val MIDDLE = LensPlace(0.5f, 0.5f)

        /** [across] and [down] kept to the picture (0 to 1). */
        fun within(across: Float, down: Float) = LensPlace(across.coerceIn(0f, 1f), down.coerceIn(0f, 1f))
    }
}

/**
 * The lens's size, in parts of the picture's [width] and [height]: wide,
 * for lines of text, by default. Kept as parts, so it follows the picture's
 * size (VIEWPORT, the keyboard).
 */
data class LensSize(val width: Float, val height: Float) {
    companion object {
        /** How the lens first comes up. */
        val DEFAULT = LensSize(0.6f, 0.25f)
        /**
         * The most of the picture the lens may cover, across and down (down:
         * of the picture less its controls' room): it shows only 1/zoom of
         * what it covers, and reaches the rest by sliding (MG-h), so it
         * always keeps room to slide (MG-n).
         */
        const val LARGEST = 0.95f
        /** From about a third of the picture to [LARGEST]; never narrower than its controls need, either ([LensGeometry]). */
        val WIDTHS = 0.35f..LARGEST
        /** From a line or two; the most is [LARGEST] of the picture less its controls' room ([LensGeometry]). */
        val HEIGHTS = 0.12f..LARGEST

        /** [width] and [height] kept to [WIDTHS] and [HEIGHTS]. */
        fun within(width: Float, height: Float) = LensSize(width.coerceIn(WIDTHS), height.coerceIn(HEIGHTS))
    }
}

/** VIEW → MAGNIFIER as the screen shows it. */
data class MagnifierUi(
    /** MAGNIFIER is ON: the lens is over the picture. */
    val on: Boolean = false,
    /** The lens's zoom, set on the lens; kept while it's OFF, so it comes back at it. */
    val zoom: LensZoom = LensZoom.DEFAULT,
    /** Where the lens is; kept while it's OFF, so it comes back there. */
    val place: LensPlace = LensPlace.MIDDLE,
    /** How big the lens is; kept while it's OFF too. */
    val size: LensSize = LensSize.DEFAULT
)

/** Where VIEW → MAGNIFIER is kept between runs (the app's settings; a map in tests). */
interface MagnifierStore {
    var magnifierOn: Boolean
    var magnifierZoom: LensZoom
    var lensPlace: LensPlace
    var lensSize: LensSize
}

/**
 * VIEW → MAGNIFIER: the lens over the picture (MAGNIFIER_DESIGN.md), shown
 * ([shown]) and kept ([store]). VIEW turns it ON and OFF; on the lens, the
 * move tab moves it, − and + zoom it, and the resize tab resizes it.
 */
class MagnifierSettingsUi(
    private val shown: ScreenPart<MagnifierUi>,
    private val store: MagnifierStore
) {
    /** VIEW → MAGNIFIER: ON puts the lens up, where and as it was; OFF puts it away. */
    fun toggle() {
        val on = !shown.current.on
        shown.update { it.copy(on = on) }
        store.magnifierOn = on
    }

    /** The lens's +: one zoom up, as far as [LensZoom]'s biggest. */
    fun zoomIn() = setZoom(shown.current.zoom.bigger)

    /** The lens's −: one zoom down, as far as [LensZoom]'s smallest. */
    fun zoomOut() = setZoom(shown.current.zoom.smaller)

    private fun setZoom(zoom: LensZoom) {
        if (zoom == shown.current.zoom) return
        shown.update { it.copy(zoom = zoom) }
        store.magnifierZoom = zoom
    }

    /** The grip is dragging the lens: it shows at [place] now, kept when the drag ends ([keep]). */
    fun moveTo(place: LensPlace) {
        shown.update { it.copy(place = place) }
    }

    /** The handle is dragging the lens's size: it shows at [size] now, kept when the drag ends ([keep]). */
    fun resizeTo(size: LensSize) {
        shown.update { it.copy(size = size) }
    }

    /** The grip or the handle let go: the lens comes up next time where and as big as it is now. */
    fun keep() {
        val now = shown.current
        store.lensPlace = now.place
        store.lensSize = now.size
    }

    companion object {
        /** What VIEW → MAGNIFIER shows at start: ON or OFF, and the lens's kept zoom, place and size. */
        fun shown(store: MagnifierStore) =
            MagnifierUi(on = store.magnifierOn, zoom = store.magnifierZoom, place = store.lensPlace, size = store.lensSize)
    }
}
