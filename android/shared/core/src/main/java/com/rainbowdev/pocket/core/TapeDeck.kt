package com.rainbowdev.pocket.core

/**
 * A machine's cassette deck, as the TAPE light's menu shows it: its keys,
 * pressed as a player presses them, and what it's doing with its counter.
 * The deck's own: what it shows comes from the machine, never a guess of
 * the app's (a tape that ends while rewinding stops the deck by itself).
 */
interface TapeDeck {
    /** The slot whose tapes the deck plays: its light's menu has the deck's keys. */
    val slot: SlotId
    fun press(key: TapeKey): TapeKeyResult
    /** What the deck's doing and its counter now; null when nothing runs or no tape is in it, and its keys would do nothing. */
    fun now(): TapeDeckNow?
}

/**
 * The deck's keys. PLAY, STOP, REWIND and FORWARD latch: one stays down until
 * another goes down, and STOP lets every other up. RESET COUNTER is a button
 * beside them: it zeroes the counter and leaves the tape as it is.
 */
enum class TapeKey(val label: String, val latches: Boolean) {
    PLAY("PLAY", latches = true),
    STOP("STOP", latches = true),
    REWIND("REWIND", latches = true),
    FORWARD("FORWARD", latches = true),
    RESET_COUNTER("RESET COUNTER", latches = false);

    companion object {
        /** The keys that latch, in the deck's order. */
        val LATCHING: List<TapeKey> = entries.filter { it.latches }
    }
}

/** What the deck's doing: the key down, or none. */
enum class TapeMotion(
    /** The key down for it; null for the one no menu key makes (RECORD, pressed by the machine's own program). */
    val key: TapeKey?
) {
    STOPPED(TapeKey.STOP),
    PLAYING(TapeKey.PLAY),
    FORWARDING(TapeKey.FORWARD),
    REWINDING(TapeKey.REWIND),
    RECORDING(null)
}

/** The deck now: what it's doing, and its counter, 0 to 999 as the machine's own shows it. */
data class TapeDeckNow(val motion: TapeMotion, val counter: Int) {
    init {
        require(counter in COUNTER) { "a deck's counter is ${COUNTER.first} to ${COUNTER.last}, not $counter" }
    }

    /** "042": as a deck's three wheels show it. */
    val counterShown: String get() = "%03d".format(counter)

    companion object {
        val COUNTER = 0..999
    }
}

/** The deck as the screen shows it: in [slot]'s light's menu, as it is [now]. */
data class TapeDeckShown(val slot: SlotId, val now: TapeDeckNow)

/** How [TapeDeck.press] went. */
sealed interface TapeKeyResult {
    data object Pressed : TapeKeyResult
    /** Nothing changed: no tape in, or nothing running; [reason] is the engine's, for the log. */
    data class Refused(val reason: String) : TapeKeyResult
}
