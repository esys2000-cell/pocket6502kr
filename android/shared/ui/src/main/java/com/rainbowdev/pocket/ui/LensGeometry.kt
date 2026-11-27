package com.rainbowdev.pocket.ui

/**
 * The room the lens's controls need, in surface pixels: the lens is never
 * narrower than [width] (they sit side by side under it), and never so tall
 * that [height] (their tabs and a gap) doesn't fit above or below it.
 */
internal data class LensControlsRoom(val width: Float, val height: Float) {
    companion object {
        /** No controls: the lens's size alone decides. */
        val NONE = LensControlsRoom(0f, 0f)
    }
}

/** Where the lens's controls go: their tabs' [top] on the surface, and whether they're [under] the lens (else over it). */
internal data class LensControlsPlace(val top: Float, val under: Boolean)

/** A part of the frame, in fractions of its width and height (0 to 1, from the top left). */
internal data class FramePart(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * The magnifier's lens on a picture drawn at [picture] (surface pixels, as
 * [picturePlacement] puts it), at [zoom], at [place], [size] big but with
 * the room its [controls] need: where the lens is drawn, what it shows,
 * where a touch on it looks, and where its move and resize tabs take it.
 * Plain numbers, so
 * it's tested without a device; the render thread and the screen both use
 * it, so they agree on where the lens is.
 *
 * The lens stays on the picture. Its place along the picture says how far
 * along the frame its strip is (MAGNIFIER_DESIGN.md section 4, MG-h), so
 * every edge can be magnified, and the strip always lies inside what the
 * lens covers: it only ever shows, magnified, something it's hiding.
 */
internal class LensGeometry(
    private val picture: Placement,
    zoom: LensZoom,
    private val place: LensPlace,
    private val size: LensSize,
    controls: LensControlsRoom = LensControlsRoom.NONE
) {
    /** At most [LensSize.LARGEST] of the picture, so it can always slide; at least its controls' width, room allowing. */
    private val width = (picture.width * LensSize.LARGEST).let { widest ->
        (picture.width * size.width).coerceIn(minOf(controls.width, widest), widest)
    }
    /** At most [LensSize.LARGEST] of the picture less its controls' room, so it can slide and they fit. */
    private val height = (picture.height * size.height)
        .coerceAtMost(LensSize.LARGEST * maxOf(picture.height - controls.height, 0f))
    /** How far the lens can travel across and down, in surface pixels. */
    private val travelX = picture.width - width
    private val travelY = picture.height - height

    /** Where the lens is drawn on the surface. */
    val lens = Placement(
        left = picture.left + place.across * travelX,
        top = picture.top + place.down * travelY,
        width = width,
        height = height
    )

    /** The strip of the frame the lens shows, magnified [zoom] times. */
    val strip: FramePart = run {
        val stripWidth = width / picture.width / zoom.times
        val stripHeight = height / picture.height / zoom.times
        FramePart(
            left = place.across * (1f - stripWidth),
            top = place.down * (1f - stripHeight),
            width = stripWidth,
            height = stripHeight
        )
    }

    /** Whether the surface point ([x], [y]) is on the lens. */
    fun covers(x: Float, y: Float): Boolean =
        x >= lens.left && x < lens.left + lens.width && y >= lens.top && y < lens.top + lens.height

    /**
     * The surface point whose picture the player sees at ([x], [y]): on the
     * lens, the one it shows magnified there; anywhere else, the point
     * itself. A tap picks what it lands on as seen (WORDS' tap-a-word).
     */
    fun seenAt(x: Float, y: Float): Pair<Float, Float> {
        if (!covers(x, y)) return x to y
        val frameX = strip.left + (x - lens.left) / lens.width * strip.width
        val frameY = strip.top + (y - lens.top) / lens.height * strip.height
        return (picture.left + frameX * picture.width) to (picture.top + frameY * picture.height)
    }

    /** Where the lens is once its grip has moved [dx], [dy] surface pixels: kept on the picture. */
    fun movedBy(dx: Float, dy: Float): LensPlace = LensPlace.within(
        across = if (travelX > 0f) place.across + dx / travelX else place.across,
        down = if (travelY > 0f) place.down + dy / travelY else place.down
    )

    /**
     * The lens's size once its handle has moved [dx] across and [taller]
     * surface pixels away from the lens (negative: towards it), kept to
     * [LensSize.WIDTHS] and [LensSize.HEIGHTS], from the size drawn (so a
     * drag has no dead stretch past a limit the controls set). It keeps its [place], so it
     * stays on the picture whatever its size.
     */
    fun resizedBy(dx: Float, taller: Float): LensSize =
        LensSize.within((width + dx) / picture.width, (height + taller) / picture.height)

    /** The room under the lens, down to the picture's bottom, in surface pixels. */
    val roomBelow: Float get() = picture.top + picture.height - (lens.top + lens.height)

    /** The room over the lens, up to the picture's top, in surface pixels. */
    val roomAbove: Float get() = lens.top - picture.top

    /**
     * Where the controls' tabs, [tabHeight] tall, go: under the lens, where
     * the hand rests, if they fit there; else over it if they fit there;
     * else on the side with more room. Always wholly on the picture, so
     * they can always be reached: with no room either side, they overlap
     * the lens's edge. [overlap]: how far they tuck under its border.
     */
    fun controlsPlace(tabHeight: Float, overlap: Float): LensControlsPlace {
        val under = roomBelow >= tabHeight || (roomAbove < tabHeight && roomBelow >= roomAbove)
        val top = if (under) lens.top + lens.height - overlap else lens.top - tabHeight + overlap
        val lowest = picture.top + picture.height - tabHeight
        return LensControlsPlace(top.coerceIn(picture.top, maxOf(picture.top, lowest)), under)
    }
}
