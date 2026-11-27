package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.ScreenPart

/** VIEW → MAGNIFIER's zooms, in the page's order. */
enum class LensZoom(val times: Float, val label: String) {
    X1_5(1.5f, "1.5×"),
    X2(2f, "2×"),
    X2_5(2.5f, "2.5×"),
    X3(3f, "3×"),
    X3_5(3.5f, "3.5×"),
    X4(4f, "4×")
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
        /** Never so narrow that its move tab and resize handle meet, nor wider than the picture. */
        val WIDTHS = 0.35f..1f
        /** Never shorter than a line or two, nor so tall it hides most of the picture. */
        val HEIGHTS = 0.12f..0.6f

        /** [width] and [height] kept to [WIDTHS] and [HEIGHTS]. */
        fun within(width: Float, height: Float) = LensSize(width.coerceIn(WIDTHS), height.coerceIn(HEIGHTS))
    }
}

/** VIEW → MAGNIFIER as the screen shows it. */
data class MagnifierUi(
    /** The lens's zoom; null while MAGNIFIER is OFF. */
    val zoom: LensZoom? = null,
    /** Where the lens is; kept while it's OFF, so it comes back there. */
    val place: LensPlace = LensPlace.MIDDLE,
    /** How big the lens is; kept while it's OFF too. */
    val size: LensSize = LensSize.DEFAULT
)

/** Where VIEW → MAGNIFIER is kept between runs (the app's settings; a map in tests). */
interface MagnifierStore {
    /** The lens's zoom; null: OFF. */
    var magnifierZoom: LensZoom?
    var lensPlace: LensPlace
    var lensSize: LensSize
}

/**
 * VIEW → MAGNIFIER: the lens over the picture (MAGNIFIER_DESIGN.md), shown
 * ([shown]) and kept ([store]). Its page picks OFF or a zoom; its grip moves
 * it, its handle resizes it.
 */
class MagnifierSettingsUi(
    private val shown: ScreenPart<MagnifierUi>,
    private val store: MagnifierStore
) {
    /** The MAGNIFIER page's pick: a zoom puts the lens up at it, null (OFF) puts it away. */
    fun pick(zoom: LensZoom?) {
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
        /** What VIEW → MAGNIFIER shows at start: the kept zoom, place and size. */
        fun shown(store: MagnifierStore) = MagnifierUi(zoom = store.magnifierZoom, place = store.lensPlace, size = store.lensSize)
    }
}
