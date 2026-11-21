package com.rainbowdev.pocket.libretro

/**
 * Time the machine has run since [start]: the time [now] gives, less what
 * passed while it was paused. A start's time limits count this, so a
 * paused game doesn't run out of time.
 */
class RunningClock(private val now: () -> Long = System::currentTimeMillis) {
    private var started = now()
    private var pausedAt: Long? = null
    private var pausedFor = 0L

    /** From zero again, running. */
    @Synchronized
    fun start() {
        started = now()
        pausedAt = null
        pausedFor = 0L
    }

    @Synchronized
    fun setPaused(paused: Boolean) {
        val at = pausedAt
        when {
            paused && at == null -> pausedAt = now()
            !paused && at != null -> {
                pausedFor += now() - at
                pausedAt = null
            }
        }
    }

    /** Milliseconds run since [start]. */
    @Synchronized
    fun elapsedMs(): Long = (pausedAt ?: now()) - started - pausedFor
}
