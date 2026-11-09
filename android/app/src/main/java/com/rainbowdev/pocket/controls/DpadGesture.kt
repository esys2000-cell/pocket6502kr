package com.rainbowdev.pocket.controls

/**
 * What one finger on one D-pad does, without any UI code, so every rule can
 * be unit tested. Each D-pad on screen makes its own [DpadGesture] per touch,
 * so two pads (one per strip) never affect each other.
 *
 * Rules:
 * - Touching down on a slice presses that slice's key. Touching down on the
 *   middle always presses the centre key.
 * - Sliding to another slice releases the old key and presses the new one.
 *   Sliding into the middle presses the centre key only if [centreOnSlide];
 *   otherwise the pad goes neutral (nothing held).
 * - Lifting releases whatever is held. If [centreOnLift], it then taps the
 *   centre key once, unless the centre key was already held (the finger
 *   was on the middle and pressed it there).
 * - A cancelled touch (e.g. the system took the gesture) releases and never
 *   taps.
 *
 * Unassigned slices still count as positions; they just press nothing.
 */
class DpadGesture(
    private val assignments: Map<DpadSector, String?>,
    private val centreOnLift: Boolean = true,
    private val centreOnSlide: Boolean = true
) {
    sealed interface Event {
        /** Hold [action] down (the key for [sector]). */
        data class Press(val sector: DpadSector, val action: String) : Event
        /** Let go of the key pressed by the last [Press]. */
        data object Release : Event
        /** Press and release [action] at once (the centre key on lift). */
        data class Tap(val action: String) : Event
    }

    /** Where the finger is, or null before [down] / after it lifts. */
    var position: DpadSector? = null
        private set

    /** The slice whose key is held down, if any. */
    var held: DpadSector? = null
        private set

    /**
     * The slice to light up: the finger's position, except the middle when
     * the finger slid in and the centre key wasn't pressed.
     */
    val lit: DpadSector?
        get() = if (position == DpadSector.CENTRE && held != DpadSector.CENTRE) null else position

    fun down(sector: DpadSector): List<Event> {
        position = sector
        return press(sector)
    }

    fun move(sector: DpadSector): List<Event> {
        if (sector == position) return emptyList()
        val events = release()
        position = sector
        if (sector != DpadSector.CENTRE || centreOnSlide) events += press(sector)
        return events
    }

    /** The finger lifted normally. */
    fun up(): List<Event> {
        val centreWasHeld = held == DpadSector.CENTRE
        val events = release()
        position = null
        if (centreOnLift && !centreWasHeld) {
            assignments[DpadSector.CENTRE]?.let { events += Event.Tap(it) }
        }
        return events
    }

    /** The touch was cancelled: release, but never tap. */
    fun cancel(): List<Event> {
        val events = release()
        position = null
        return events
    }

    private fun press(sector: DpadSector): MutableList<Event> {
        val action = assignments[sector] ?: return mutableListOf()
        held = sector
        return mutableListOf(Event.Press(sector, action))
    }

    private fun release(): MutableList<Event> {
        if (held == null) return mutableListOf()
        held = null
        return mutableListOf(Event.Release)
    }
}
