package com.pocket6502.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Progress of a clipboard paste: [typed] of [total] characters taken so far. */
data class PasteUi(val typed: Int, val total: Int)

/**
 * Types clipboard text into the machine at the fastest set speed, and puts
 * the user's speed back when it ends. [onProgress] gets the progress while it
 * runs and null when it ends. Polls the bridge on [scope] (off the main thread).
 */
class ClipboardPaste(
    private val bridge: EmulatorBridgeApi,
    private val scope: CoroutineScope,
    private val alive: () -> Boolean,
    private val fastestSpeedPercent: () -> Int,
    private val userSpeedPercent: () -> Int,
    private val onProgress: (PasteUi?) -> Unit,
    private val pollMs: Long = Pocket6502Constants.PASTE_POLL_MS
) {
    private var job: Job? = null

    /** True while a paste is being typed (until [onProgress] gets null). */
    @Volatile
    var active = false
        private set

    /** Starts typing [keys] ([charCount] characters); false if the machine isn't running. */
    fun start(keys: ByteArray, charCount: Int): Boolean {
        if (!alive() || charCount == 0) return false
        cancel()
        if (bridge.nativePasteText(keys) < 0) return false
        active = true
        onProgress(PasteUi(0, charCount))
        bridge.nativeSetSpeedPercent(fastestSpeedPercent())
        job = scope.launch {
            try {
                while (true) {
                    delay(pollMs)
                    if (!alive()) break
                    val remaining = bridge.nativeGetPasteRemaining()
                    if (remaining < 0) break
                    onProgress(PasteUi(charCount - remaining, charCount))
                }
            } finally {
                finish()
            }
        }
        return true
    }

    /** Stops a paste; characters already typed stay on the Apple's screen. */
    fun cancel() {
        val running = job ?: return
        job = null
        if (alive()) bridge.nativeCancelPaste()
        running.cancel()
        finish()
    }

    @Synchronized
    private fun finish() {
        if (!active) return
        active = false
        // The speed first, so "ended" (null) is the last thing that happens.
        if (alive()) bridge.nativeSetSpeedPercent(userSpeedPercent())
        onProgress(null)
    }
}
