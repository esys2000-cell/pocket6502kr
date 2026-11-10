package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What is being typed, which says how: the caller names the kind, and the paste follows
 * from it.
 *
 * @property shown the paste bar shows it, with progress and cancel.
 * @property fast typed at the fastest set speed, the user's speed put back after.
 */
enum class PasteStyle(val shown: Boolean, val fast: Boolean) {
    /** INPUT → PASTE: text of any length; watched, cancellable, and quick. */
    CLIPBOARD(shown = true, fast = true),

    /**
     * A command (INPUT → WORDS): short, so nothing to watch or speed up. At the user's
     * speed, the game's reply (a beep, music) plays as it should.
     */
    COMMAND(shown = false, fast = false)
}

/** How often a paste checks whether the machine has taken all the text. */
private const val PASTE_POLL_MS = 100L

/** Progress of a paste: [typed] of [total] characters taken so far. */
data class PasteUi(val typed: Int, val total: Int, val style: PasteStyle = PasteStyle.CLIPBOARD) {
    val shown get() = style.shown
}

/**
 * Types text into the machine, as its [PasteStyle] says. [onProgress] gets the progress
 * while it runs and null when it ends. Polls the bridge on [scope] (off the main thread).
 */
class ClipboardPaste(
    private val engine: Engine,
    private val scope: CoroutineScope,
    private val alive: () -> Boolean,
    private val fastestSpeedPercent: () -> Int,
    private val userSpeedPercent: () -> Int,
    private val onProgress: (PasteUi?) -> Unit,
    private val pollMs: Long = PASTE_POLL_MS
) {
    private var job: Job? = null
    private var style = PasteStyle.CLIPBOARD

    /** True while a paste is being typed (until [onProgress] gets null). */
    @Volatile
    var active = false
        private set

    /** Starts typing [keys] ([charCount] characters); false if the machine isn't running. */
    fun start(keys: ByteArray, charCount: Int, style: PasteStyle = PasteStyle.CLIPBOARD): Boolean {
        if (!alive() || charCount == 0) return false
        cancel()
        val paste = engine.capabilities.paste ?: return false
        if (paste.start(keys) < 0) return false
        this.style = style
        active = true
        onProgress(PasteUi(0, charCount, style))
        if (style.fast) engine.setSpeedPercent(fastestSpeedPercent())
        job = scope.launch {
            try {
                while (true) {
                    delay(pollMs)
                    if (!alive()) break
                    val remaining = paste.remaining()
                    if (remaining < 0) break
                    onProgress(PasteUi(charCount - remaining, charCount, style))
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
        if (alive()) engine.capabilities.paste?.cancel()
        running.cancel()
        finish()
    }

    @Synchronized
    private fun finish() {
        if (!active) return
        active = false
        // The speed first, so "ended" (null) is the last thing that happens.
        if (style.fast && alive()) engine.setSpeedPercent(userSpeedPercent())
        onProgress(null)
    }
}
