package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What a running machine is asked again and again: the drive lights, its
 * keyboard as it is now ([Capabilities.keyboardNow]), its tape deck
 * ([Capabilities.tapeDeck]), and how a START A PROGRAM is going. Polled off the main thread on [scope]: the native calls
 * briefly wait for the emulator lock, which a save/load state can hold for a
 * moment.
 */
class MachinePolls(
    private val engine: Engine,
    private val scope: CoroutineScope,
    private val alive: () -> Boolean,
    private val onDiskActivity: (DriveActivity) -> Unit,
    /** The keyboard, when it changes; null once the machine stops. */
    private val onKeyboard: (KeyboardNow?) -> Unit,
    /** The tape deck, when it changes; null once the machine stops, or when it has none or no tape in it. */
    private val onTapeDeck: (TapeDeckShown?) -> Unit,
    /** A toast over the game. */
    private val onNotice: (text: String) -> Unit,
    private val log: AppLog
) {
    private var watchJob: Job? = null
    private var programStartJob: Job? = null

    /** Drive lights, the keyboard and the tape deck, until the machine stops. */
    fun startWatching() {
        watchJob?.cancel()
        watchJob = scope.launch {
            var keyboard: KeyboardNow? = null
            var tape: TapeDeckShown? = null
            while (alive()) {
                engine.capabilities.mediaActivity?.snapshot()?.let(onDiskActivity)
                val now = engine.capabilities.keyboardNow?.read()
                if (now !== keyboard) {
                    keyboard = now
                    onKeyboard(now)
                }
                val deck = engine.capabilities.tapeDeck?.let { deck -> deck.now()?.let { TapeDeckShown(deck.slot, it) } }
                if (deck != tape) {
                    tape = deck
                    onTapeDeck(deck)
                }
                delay(WATCH_POLL_MS)
            }
        }
    }

    /**
     * START A PROGRAM: says "Starting …" at once, then waits for the bridge's
     * outcome (it gives up by itself after about 10 emulated seconds) and
     * logs it. No second toast: it could come well into the disk's intro,
     * and when the program can't be started the disk just boots normally.
     */
    fun watchProgramStart(start: FamilyStart) {
        programStartJob?.cancel()
        programStartJob = scope.launch {
            onNotice("Starting ${start.title}… (best effort)")
            val port = engine.capabilities.programStart ?: run {
                log.info("start a program $start: this machine has no START A PROGRAM")
                return@launch
            }
            while (alive()) {
                val outcome = port.outcome()
                if (outcome is ProgramStartOutcome.Ended) {
                    log.info("start a program $start: ${outcome.description}")
                    break
                }
                delay(AUTO_START_POLL_MS)
            }
        }
    }

    /** Stops both; the drive lights go off, and the keyboard and the tape deck are no machine's. */
    fun stop() {
        programStartJob?.cancel()
        watchJob?.cancel()
        onDiskActivity(DriveActivity.IDLE)
        onKeyboard(null)
        onTapeDeck(null)
    }

    private companion object {
        const val WATCH_POLL_MS = 250L
        const val AUTO_START_POLL_MS = 250L
    }
}
