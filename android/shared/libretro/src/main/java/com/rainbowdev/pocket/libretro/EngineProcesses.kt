package com.rainbowdev.pocket.libretro

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The app's engine processes, one at a time (SHARED_MODULES_DESIGN.md 9.10).
 * A new one is launched only once the last has died: Android may otherwise
 * hand back the process that's still closing, and a core takes one game per
 * process. An app has one, made by its composition root and given to each
 * libretro family, so the rule holds across all of them.
 */
class EngineProcesses(
    private val launcher: ProcessLauncher,
    /** How long a new process waits for the last to die. */
    private val closingTimeoutMs: Long = CLOSING_TIMEOUT_MS
) {
    private val lock = Any()
    /** Counted down when the last process launched has died; null before the first. */
    private var lastAlive: CountDownLatch? = null

    /** A fresh engine process, once the last has died. Blocks: call it on a control thread. */
    fun open(): OpenResult = synchronized(lock) {
        val last = lastAlive
        if (last != null && !last.await(closingTimeoutMs, TimeUnit.MILLISECONDS)) return OpenResult.LastStillClosing
        val alive = CountDownLatch(1)
        val process = launcher.launch { alive.countDown() } ?: return OpenResult.CouldntStart
        lastAlive = alive
        OpenResult.Opened(process)
    }

    private companion object {
        const val CLOSING_TIMEOUT_MS = 5_000L
    }
}

/** What [EngineProcesses.open] did. */
sealed interface OpenResult {
    data class Opened(val process: EngineProcess) : OpenResult
    /** The last process hasn't died yet (its game wasn't closed, or it hangs). */
    data object LastStillClosing : OpenResult
    data object CouldntStart : OpenResult
}
