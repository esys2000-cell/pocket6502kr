package com.rainbowdev.pocket.design.hints

/** How a hint draws attention, besides its bubble and frame. */
enum class HintGesture {
    /** Just the bubble. */
    NONE,
    /** A hand taps the target, with a ring pulsing round it. */
    TAP,
    /** A hand presses and holds the target, a ring filling round its fingertip as it's held. */
    HOLD,
    /** A hand slides up and down the target. */
    SLIDE_VERTICAL,
    /** A hand pinches in the middle of the target. */
    PINCH,
    /** A hand drags from the target off to its left (a palette tile onto the left strip). */
    DRAG_LEFT,
    /** A hand flicks the target up and away, fading as it goes (a word of yours, forgotten). */
    FLICK
}

/** When a hint is used up, never to show again (HELP → RESET HINTS brings it back). */
enum class HintSeen {
    /** As it appears: most hints, so none comes back over a game being played. */
    WHEN_SHOWN,

    /**
     * Once it's read: answered (closed by a tap or a long press, or a
     * controller press), or on screen [HintController.READ_MS] before a
     * touch closed it, or left its full time. A scroll or drag that closes it
     * sooner doesn't use it up, so on a screen that scrolls it shows again
     * once things settle, on what's in view then.
     */
    WHEN_READ
}

/**
 * One hint: what it says, what it points at, and when it's due. It shows
 * only while its targets are on screen and their layer is in front
 * ([HintRules]); [due] adds anything else it needs (default: nothing).
 * [alsoTarget]: a second thing it points at; the bubble then sits between
 * the two, with an arrow to each (both strips in CONTROLLER).
 * [warning]: drawn in amber (something isn't working yet).
 * [waitMs]: how long it must stay due before it shows.
 * [seenKey]: what it's kept as once seen; its [id]'s key, unless each
 * family's own wording of it is seen apart. [seen]: when it's used up.
 */
class HintSpec(
    val id: HintId,
    val target: HintTarget,
    val title: String,
    val text: String,
    val gesture: HintGesture = HintGesture.NONE,
    val warning: Boolean = false,
    val alsoTarget: HintTarget? = null,
    val waitMs: Long = HintController.SETTLE_MS,
    val due: (HintSignals) -> Boolean = { true },
    val seenKey: String = id.key,
    val seen: HintSeen = HintSeen.WHEN_SHOWN
) {
    /** Everything it points at; all must be on screen for it to show. */
    val targets: List<HintTarget> get() = listOfNotNull(target, alsoTarget)

    /** The layer that must be in front: its main target's. */
    val layer: HintLayer get() = target.layer
}
