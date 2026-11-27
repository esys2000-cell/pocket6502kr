package com.rainbowdev.pocket.ui

/** A part of the frame, in fractions of its width and height (0 to 1, from the top left). */
internal data class FramePart(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * The magnifier's lens on a picture drawn at [picture] (surface pixels, as
 * [picturePlacement] puts it), at [zoom], at [place]: where the lens is
 * drawn, what it shows, and where a touch on it looks. Plain numbers, so
 * it's tested without a device; the render thread and the screen both use
 * it, so they agree on where the lens is.
 *
 * The lens stays on the picture. Its place along the picture says how far
 * along the frame its strip is (MAGNIFIER_DESIGN.md section 4, MG-h), so
 * every edge can be magnified, and the strip always lies inside what the
 * lens covers: it only ever shows, magnified, something it's hiding.
 */
internal class LensGeometry(private val picture: Placement, zoom: LensZoom, private val place: LensPlace) {
    private val width = picture.width * WIDTH
    private val height = picture.height * HEIGHT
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
        val stripWidth = WIDTH / zoom.times
        val stripHeight = HEIGHT / zoom.times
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

    companion object {
        /** The lens's size, in parts of the picture's: wide, for lines of text. */
        const val WIDTH = 0.6f
        const val HEIGHT = 0.25f
    }
}
