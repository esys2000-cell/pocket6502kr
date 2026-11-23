package com.rainbowdev.pocket.design.hints

/** A box on screen, in pixels (plain, so placement is unit tested). */
data class HintRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    val centerX get() = (left + right) / 2f
    val centerY get() = (top + bottom) / 2f

    /** The same rect moved by ([dx], [dy]). */
    fun shifted(dx: Float, dy: Float) = HintRect(left + dx, top + dy, right + dx, bottom + dy)

    /** ([x], [y]) is on it, its edges included. */
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
}

/** Which side of its target a bubble sits on (where the arrow leaves the bubble). */
enum class HintSide { ABOVE, BELOW, LEFT, RIGHT }

/**
 * One arrow from the bubble to a target: it leaves the bubble's edge at
 * ([baseX], [baseY]) and ends at ([tipX], [tipY]) on the target's edge.
 * [side]: where the bubble is, seen from the target.
 */
data class HintArrow(val side: HintSide, val baseX: Float, val baseY: Float, val tipX: Float, val tipY: Float)

/** Where a bubble goes (its top-left corner) and its arrows. */
data class HintPlacement(val x: Float, val y: Float, val arrows: List<HintArrow>)

object HintPlacements {
    /**
     * Places a [bubbleWidth] × [bubbleHeight] bubble beside [target] on a
     * [screenWidth] × [screenHeight] screen, [gap] away from it and at least
     * [margin] from the edges. Targets low on the screen (the toolbar) get
     * the bubble above; others get it on the side with more room. A target
     * with no room on any side (the picture, nearly the whole screen) gets
     * it over the target with no arrow (its frame shows what's meant):
     * just above [keepClear] (the hand), or below it when there's no room
     * above; with no hand, near the target's top.
     */
    fun place(
        target: HintRect,
        bubbleWidth: Float,
        bubbleHeight: Float,
        screenWidth: Float,
        screenHeight: Float,
        gap: Float,
        margin: Float,
        keepClear: HintRect? = null
    ): HintPlacement {
        val roomLeft = target.left - gap - margin
        val roomRight = screenWidth - target.right - gap - margin
        val roomAbove = target.top - gap - margin
        val roomBelow = screenHeight - target.bottom - gap - margin
        val clamp = Clamp(bubbleWidth, bubbleHeight, screenWidth, screenHeight, margin)
        val fitsNowhere = roomLeft < bubbleWidth && roomRight < bubbleWidth &&
            roomAbove < bubbleHeight && roomBelow < bubbleHeight
        if (fitsNowhere) {
            val x = clamp.x(target.centerX - bubbleWidth / 2f)
            val y = when {
                keepClear == null -> target.top + gap
                keepClear.top - gap - bubbleHeight >= margin -> keepClear.top - gap - bubbleHeight
                else -> keepClear.bottom + gap
            }
            return HintPlacement(x, clamp.y(y), emptyList())
        }
        val side = when {
            isLow(target, screenHeight) -> HintSide.ABOVE
            roomRight >= bubbleWidth && roomRight >= roomLeft -> HintSide.RIGHT
            roomLeft >= bubbleWidth -> HintSide.LEFT
            roomAbove >= bubbleHeight -> HintSide.ABOVE
            else -> HintSide.BELOW
        }
        return when (side) {
            HintSide.ABOVE -> {
                val x = clamp.x(target.centerX - bubbleWidth / 2f)
                val y = clamp.y(target.top - gap - bubbleHeight)
                val ax = target.centerX.coerceIn(x, x + bubbleWidth)
                HintPlacement(x, y, listOf(HintArrow(side, ax, y + bubbleHeight, ax, target.top)))
            }
            HintSide.BELOW -> {
                val x = clamp.x(target.centerX - bubbleWidth / 2f)
                val y = clamp.y(target.bottom + gap)
                val ax = target.centerX.coerceIn(x, x + bubbleWidth)
                HintPlacement(x, y, listOf(HintArrow(side, ax, y, ax, target.bottom)))
            }
            HintSide.RIGHT -> {
                val x = clamp.x(target.right + gap)
                val y = clamp.y(target.centerY - bubbleHeight / 2f)
                val ay = target.centerY.coerceIn(y, y + bubbleHeight)
                HintPlacement(x, y, listOf(HintArrow(side, x, ay, target.right, ay)))
            }
            HintSide.LEFT -> {
                val x = clamp.x(target.left - gap - bubbleWidth)
                val y = clamp.y(target.centerY - bubbleHeight / 2f)
                val ay = target.centerY.coerceIn(y, y + bubbleHeight)
                HintPlacement(x, y, listOf(HintArrow(side, x + bubbleWidth, ay, target.left, ay)))
            }
        }
    }

    /**
     * How wide a bubble may be ([maxWidth] at most) to sit beside [target],
     * on a [screenWidth] screen, [gap] from it and [margin] from the edge:
     * narrower, down to [minWidth], when the roomier side has only that
     * much, so a wide target by an edge (the library's grid, with DRIVES on
     * its left) gets its bubble beside it, not over it. [maxWidth] when a
     * side has room for it, when neither has [minWidth], or for a target low
     * on the screen, whose bubble goes above ([place]).
     */
    fun widthBeside(
        target: HintRect,
        maxWidth: Float,
        minWidth: Float,
        screenWidth: Float,
        screenHeight: Float,
        gap: Float,
        margin: Float
    ): Float {
        if (isLow(target, screenHeight)) return maxWidth
        val room = maxOf(target.left - gap - margin, screenWidth - target.right - gap - margin)
        return if (room in minWidth..maxWidth) room else maxWidth
    }

    /** A target low on the screen (the toolbar): its bubble goes above. */
    private fun isLow(target: HintRect, screenHeight: Float) = target.top > screenHeight * 0.6f

    /**
     * Places the bubble halfway between [left] and [right] (the two strips),
     * level with their middle, with an arrow to each.
     */
    fun placeBetween(
        left: HintRect,
        right: HintRect,
        bubbleWidth: Float,
        bubbleHeight: Float,
        screenWidth: Float,
        screenHeight: Float,
        margin: Float
    ): HintPlacement {
        val clamp = Clamp(bubbleWidth, bubbleHeight, screenWidth, screenHeight, margin)
        val x = clamp.x((left.right + right.left) / 2f - bubbleWidth / 2f)
        val y = clamp.y((left.centerY + right.centerY) / 2f - bubbleHeight / 2f)
        val ay = y + bubbleHeight / 2f
        return HintPlacement(
            x, y,
            listOf(
                HintArrow(HintSide.RIGHT, x, ay, left.right, ay),
                HintArrow(HintSide.LEFT, x + bubbleWidth, ay, right.left, ay)
            )
        )
    }

    /** Keeps a bubble [margin] inside the screen. */
    private class Clamp(
        private val w: Float,
        private val h: Float,
        private val screenWidth: Float,
        private val screenHeight: Float,
        private val margin: Float
    ) {
        fun x(x: Float) = x.coerceIn(margin, (screenWidth - w - margin).coerceAtLeast(margin))
        fun y(y: Float) = y.coerceIn(margin, (screenHeight - h - margin).coerceAtLeast(margin))
    }
}
