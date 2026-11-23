package com.rainbowdev.pocket.design.hints

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * HELP → HINTS (HINTS_DESIGN.md): which hint shows, and when. No Android
 * code, so it's unit tested; the time is passed in. Lives in the ViewModel,
 * so a rotation doesn't show a hint again.
 *
 * - One hint at a time. A hint shows once, ever: it's marked seen when it
 *   appears, or for some once it's read ([HintSeen]); HELP → RESET
 *   HINTS shows them all again.
 * - A hint waits until it has been due for its [HintSpec.waitMs] (normally
 *   [SETTLE_MS]), so a screen that's only passing through (a menu closing, a
 *   mode switching) doesn't flash one.
 * - It goes after [SHOW_MS], on [dismiss] (a controller press) or [touchDown]
 *   (any touch; both still do what they do), or as soon as it's no longer due.
 * - After one goes, the next waits at least [GAP_MS].
 *
 * [catalog]: the hints of the machine chosen now, in priority order
 * ([HintCatalogs.of]); read each [tick], so they follow a model switch.
 */
class HintController(private val store: HintStore, private val catalog: () -> List<HintSpec>) {

    /** HELP → HINTS is on. */
    var enabled: Boolean by mutableStateOf(store.enabled)
        private set

    /** The hint showing now; null for none. */
    var current: HintSpec? by mutableStateOf(null)
        private set

    private var signals = HintSignals()
    private var onScreen: Set<HintTarget> = emptySet()
    private val hosts = mutableListOf<Host>()
    private var shownAt = 0L
    private var closedAt: Long? = null
    private var pending: HintId? = null
    private var pendingSince = 0L

    private class Host(val targets: HintTargets, val dialog: Boolean)

    /**
     * A [HintHost] is on screen: the screen's own, or one inside a popup
     * ([dialog]). While any popup's is, DIALOG is the layer in front.
     */
    fun attach(targets: HintTargets, dialog: Boolean) {
        if (hosts.none { it.targets === targets }) hosts += Host(targets, dialog)
    }

    fun detach(targets: HintTargets) {
        hosts.removeAll { it.targets === targets }
    }

    /** What the app is doing now and which targets are on screen. */
    fun update(signals: HintSignals, onScreen: Set<HintTarget>, now: Long) {
        report(signals)
        tick(now, onScreen)
    }

    /** The screen reports what it's doing whenever that changes. */
    fun report(signals: HintSignals) {
        this.signals = signals
    }

    /**
     * Time passed: show a hint that's settled, or close one that's done.
     * [onScreen] null: every attached host's targets.
     */
    fun tick(now: Long, onScreen: Set<HintTarget>? = null) {
        this.onScreen = onScreen ?: hosts.flatMapTo(mutableSetOf()) { it.targets.onScreen() }
        if (!enabled) return
        val signals = if (hosts.any { it.dialog }) signals.copy(front = HintLayer.DIALOG) else signals
        val onScreenNow = this.onScreen
        current?.let { shown ->
            if (now - shownAt >= SHOW_MS) {
                use(shown)
                close(now)
            } else if (!HintRules.stillDue(shown, signals, onScreenNow)) {
                close(now)
            }
            return
        }
        closedAt?.let { if (now - it < GAP_MS) return }
        val next = HintRules.next(signals, onScreenNow, store.seen, catalog())
        if (next == null) {
            pending = null
            return
        }
        if (pending != next.id) {
            pending = next.id
            pendingSince = now
            return
        }
        if (now - pendingSince >= next.waitMs) show(next, now)
    }

    /** A controller press: the hint goes, answered (what was pressed still acts). */
    fun dismiss(now: Long) {
        val shown = current ?: return
        use(shown)
        close(now)
    }

    /**
     * A finger touched the screen: the hint goes at once, out of the way
     * (what's touched still acts). One on screen [READ_MS] or more was read,
     * so it's used up, whatever the touch. Returns it, for [answered] once
     * the touch turns out to be a tap or a long press, not a scroll.
     */
    fun touchDown(now: Long): HintSpec? {
        val shown = current ?: return null
        if (now - shownAt >= READ_MS) use(shown)
        close(now)
        return shown
    }

    /** The touch that closed [spec] ([touchDown]) was a tap or a long press: it was read, so it's used up. */
    fun answered(spec: HintSpec) = use(spec)

    fun switchOn(on: Boolean) {
        store.enabled = on
        enabled = on
        current = null
        pending = null
    }

    /** HELP → RESET HINTS: every hint can show again. */
    fun resetSeen() {
        store.seen = emptySet()
        pending = null
    }

    private fun show(spec: HintSpec, now: Long) {
        if (spec.seen == HintSeen.WHEN_SHOWN) use(spec)
        current = spec
        shownAt = now
        pending = null
    }

    /** [spec] never shows again (until RESET HINTS). */
    private fun use(spec: HintSpec) {
        if (spec.seenKey !in store.seen) store.seen = store.seen + spec.seenKey
    }

    private fun close(now: Long) {
        current = null
        closedAt = now
    }

    companion object {
        const val SETTLE_MS = 700L
        const val SHOW_MS = 30_000L

        /** Long enough to read a hint's line or two: a touch after it uses the hint up. */
        const val READ_MS = 3_000L
        const val GAP_MS = 1_500L
    }
}
