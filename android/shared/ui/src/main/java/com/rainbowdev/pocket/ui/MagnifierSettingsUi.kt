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

/** VIEW → MAGNIFIER as the screen shows it. */
data class MagnifierUi(
    /** The lens's zoom; null while MAGNIFIER is OFF. */
    val zoom: LensZoom? = null,
    /** Where the lens is; kept while it's OFF, so it comes back there. */
    val place: LensPlace = LensPlace.MIDDLE
)

/** Where VIEW → MAGNIFIER is kept between runs (the app's settings; a map in tests). */
interface MagnifierStore {
    /** The lens's zoom; null: OFF. */
    var magnifierZoom: LensZoom?
    var lensPlace: LensPlace
}

/**
 * VIEW → MAGNIFIER: the lens over the picture (MAGNIFIER_DESIGN.md), shown
 * ([shown]) and kept ([store]). Its page picks OFF or a zoom; its grip moves
 * it.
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

    /** The grip is dragging the lens: it shows at [place] now, kept when the drag ends ([keepPlace]). */
    fun moveTo(place: LensPlace) {
        shown.update { it.copy(place = place) }
    }

    /** The grip let go: where the lens is now is where it comes up next time. */
    fun keepPlace() {
        store.lensPlace = shown.current.place
    }

    companion object {
        /** What VIEW → MAGNIFIER shows at start: the kept zoom and place. */
        fun shown(store: MagnifierStore) = MagnifierUi(zoom = store.magnifierZoom, place = store.lensPlace)
    }
}
