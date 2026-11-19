package com.rainbowdev.pocket.input

/**
 * A fire button's TURBO (FIRE SETTINGS, on its ⚙ in the profile editor):
 * while the button is held, its fire goes down and up [pressesPerSecond]
 * times a second, as a turbo joystick's did. A turbo joystick had its own
 * clock, so the rate is the player's time, not the machine's: the same at
 * any SPEED.
 */
data class Turbo(val pressesPerSecond: Int = DEFAULT_RATE) {
    /** How long the fire stays down, then up: half of each press. */
    val halfPressMs: Long get() = HALF_SECOND_MS / pressesPerSecond

    /** The rate out of its range, said of [name] ("Fire button"). */
    fun rangeProblems(name: String): List<String> = buildList {
        if (pressesPerSecond !in RATES) add("$name turbo must be between ${RATES.first} and ${RATES.last} presses a second")
    }

    companion object {
        /**
         * Presses a second. Each half press lasts two of the C64's PAL frames
         * at 15, so a game that reads the stick once a frame sees every one.
         */
        val RATES = 5..15
        const val DEFAULT_RATE = 10
        private const val HALF_SECOND_MS = 500L
    }
}

/** A clock for work that repeats on the input's thread ([AppTicker] in the app: the main thread's). */
fun interface Ticker {
    /** Calls [tick] every [periodMs], the first after one period, until the [Ticking] is stopped. */
    fun every(periodMs: Long, tick: () -> Unit): Ticking
}

/** A [Ticker]'s repeating call; stopped, it never calls again. */
fun interface Ticking {
    fun stop()
}

/**
 * The TURBO fire buttons held: each one's fire is down at once, then up and
 * down again every half press ([Turbo.halfPressMs]) until it's let go, when
 * its fire goes up. Each button pulses on its own, at its own rate; [fire]
 * gets every change, as a plain fire button's press and release.
 *
 * Plain Kotlin, on the input's thread (the [ticker]'s).
 */
internal class TurboFire(
    private val ticker: Ticker,
    private val fire: (mask: Int, source: String, down: Boolean) -> Unit
) {
    private inner class Pulse(val mask: Int, val source: String, turbo: Turbo) {
        var down = true
        val ticking: Ticking = ticker.every(turbo.halfPressMs) {
            down = !down
            fire(mask, source, down)
        }
    }

    private val held = mutableMapOf<String, Pulse>()

    /** [source]'s button, for the fire buttons in [mask], is held with [turbo]: its fire goes down now and pulses. */
    fun press(mask: Int, source: String, turbo: Turbo) {
        release(source)
        fire(mask, source, true)
        held[source] = Pulse(mask, source, turbo)
    }

    /** [source]'s button is let go: its fire goes up and stops pulsing. False when it wasn't a turbo button held. */
    fun release(source: String): Boolean {
        val pulse = held.remove(source) ?: return false
        pulse.ticking.stop()
        if (pulse.down) fire(pulse.mask, source, false)
        return true
    }

    /** Every turbo button stops pulsing, its fire left as it is: the caller lets go of everything. */
    fun stopAll() {
        held.values.forEach { it.ticking.stop() }
        held.clear()
    }
}
