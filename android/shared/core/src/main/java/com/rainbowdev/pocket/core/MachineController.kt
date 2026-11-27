package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Everything that wants the emulator paused says so with a reason. */
enum class PauseReason {
    /** The app is in the background. */
    BACKGROUND,
    /** A dialog, overlay, editor or menu is showing. */
    UI,
    /** The toolbar menu is open. */
    MENU
}

sealed class StartResult {
    /** Running; [warnings] are worth telling the user (a setting that failed, a save state that didn't load). */
    data class Started(val warnings: List<String>) : StartResult()
    /** No machine, for [problem]. */
    data class NotStarted(val problem: StartProblem) : StartResult()
}

/** What RESET does in the current state. */
enum class ResetAction {
    /** The machine runs: reset it, like Ctrl-Reset. */
    WARM_RESET,
    /** The machine runs but can't boot what's in the drives (see [MachineController.resetAction]): restart it. */
    RESTART,
    /** Nothing runs: start a machine. */
    COLD_BOOT
}

/**
 * The emulated machine's life: start, stop, reset, pause, and which of those
 * RESET means. Knows nothing of Android or the UI, so it can be tested with
 * a fake [engine].
 *
 * Lifecycle native calls (start, settings at start-up, stop, reset) run on
 * [control], a single thread, so they never overlap. Pause changes and quick
 * calls ([ifAlive]) are made on the caller's thread; the native side locks
 * each call against the machine's frame and its teardown (jni_lifecycle.cpp).
 * Whole operations that start, stop or change the machine (boot, model
 * switch, save state, disk change) go through [exclusive], so they run one
 * at a time in the order asked.
 */
class MachineController(
    private val engine: Engine,
    private val control: CoroutineDispatcher
) {
    private val ops = Mutex()

    /**
     * The set speeds [model]'s engine accepts. The engines own them
     * (jni_lifecycle.cpp from AppleWin's SPEED_MAX; kegs_machine.h); they
     * never change, and asking needs no machine running.
     */
    fun speedLimits(model: MachineModel): IntRange = engine.speedLimits(model)

    /** The frames [model]'s engine draws, with or without its border; no machine needed, like [speedLimits]. */
    fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize = engine.frameSize(model, showBorder)

    /** [model]'s picture as its screen shows it, with or without its border; no machine needed. */
    fun pictureShape(model: MachineModel, showBorder: Boolean): PictureShape =
        PictureShape(engine.frameSize(model, showBorder), engine.pixelAspect(model), engine.frameLines(model))

    /** The running engine's frames, for the screen. */
    val frames = FrameSource(engine::copyFrame)

    /** A machine is running and safe to call. */
    @Volatile
    var alive = false
        private set

    /**
     * The running machine's [MediaSlot.onlyAtStart] slots that were empty at
     * its start: media put in one since needs a restart (see [resetAction]).
     */
    @Volatile
    private var emptyAtStart: Set<SlotId> = emptySet()

    /**
     * The running machine's own drives ([MachineModel.slots]). The app keeps
     * every family's drives, but only these can be told about a disk.
     */
    @Volatile
    private var drivesAtStart: Set<SlotId> = emptySet()

    /** A machine is running and [drive] is one of its own: a disk put in or taken out of it reaches the machine. */
    fun hasDrive(drive: SlotId): Boolean = alive && drive in drivesAtStart

    /**
     * The running engine's reset starts the disks ([Capabilities.resetStartsMedia]).
     * False on the IIgs, so RESET and BOOT restart it instead.
     */
    @Volatile
    var resetStartsDisks = true
        private set

    /**
     * The IIgs ROM the last machine started on: null on the Apple II.
     * Kept after it stops, so starting again from the drives stays on it.
     */
    @Volatile
    var romChoice: RomChoice? = null
        private set

    // --- Pause ---
    // The machine runs only when no reason is left and nothing holds it
    // (holdingPause); a newly started machine picks up the current state
    // before its first frame.

    private val pauseReasons = mutableSetOf<PauseReason>()
    private var pauseHolds = 0

    fun pauseWanted(): Boolean =
        synchronized(pauseReasons) { pauseReasons.isNotEmpty() || pauseHolds > 0 }

    fun setPaused(reason: PauseReason, paused: Boolean) = changePause {
        if (paused) pauseReasons += reason else pauseReasons -= reason
    }

    /** True when keys should go to the machine: it runs and no menu, dialog or editor is open. */
    fun acceptsGameKeys(): Boolean = alive && synchronized(pauseReasons) {
        PauseReason.UI !in pauseReasons && PauseReason.MENU !in pauseReasons
    }

    /** Keeps the machine paused while [block] runs. */
    suspend fun <T> holdingPause(block: suspend () -> T): T {
        hold()
        try {
            return block()
        } finally {
            release()
        }
    }

    /** Keeps the machine paused until [release]. For a hold taken now and let go later, elsewhere. */
    fun hold() = changePause { pauseHolds++ }

    /**
     * Lets go of one [hold]. A release with no hold left does nothing, so a
     * caller releasing twice can't make a later hold leave the machine running.
     */
    fun release() = changePause { if (pauseHolds > 0) pauseHolds-- }

    /** Re-sends the pause state wanted now (start-up picks up changes made while booting). */
    private fun applyPause() = changePause {}

    /**
     * Changes who wants the machine paused, and tells the machine, in one
     * lock: whichever threads change it, the last native call made matches
     * the latest state. Without that, a thread could work out "paused", be
     * overtaken by one that unpauses, and then pause the machine with no
     * reason left. The native call waits at most for the frame being run.
     */
    private inline fun changePause(change: () -> Unit) {
        synchronized(pauseReasons) {
            change()
            if (alive) engine.setPaused(pauseReasons.isNotEmpty() || pauseHolds > 0)
        }
    }

    // --- Lifecycle ---

    /** Runs [block] with no other machine operation in flight. */
    suspend fun <T> exclusive(block: suspend () -> T): T = ops.withLock { block() }

    /** Runs [block] on the control thread. */
    suspend fun <T> onControl(block: Engine.() -> T): T = withContext(control) { engine.block() }

    /** Runs [block] now if a machine is running; null if not. For quick calls (a setting changed). */
    fun <T> ifAlive(block: Engine.() -> T): T? = if (alive) engine.block() else null

    /**
     * Starts a machine as [start] says, replacing any running one. [afterInit]
     * runs on the control thread after the settings are applied and before
     * the first frame (to load a save state); it returns warnings. Call
     * inside [exclusive].
     */
    suspend fun start(start: EngineStart, afterInit: (Engine.() -> List<String>)? = null): StartResult {
        if (alive) stop()
        val result = withContext(control) { engine.start(start) }
        if (result is EngineStartResult.NotStarted) return StartResult.NotStarted(result.problem)

        val warnings = withContext(control) {
            val messages = mutableListOf<String>()
            val failed = mutableListOf<String>()
            val capabilities = engine.capabilities
            val settings = start.settings
            settings.videoMode?.let { mode -> capabilities.videoModes?.set(mode.index)?.let { if (it < 0) failed += "video $it" } }
            engine.setSpeedPercent(settings.speedPercent).let { if (it < 0) failed += "speed $it" }
            engine.setVolume(settings.speakerVolumePercent).let { if (it < 0) failed += "speaker $it" }
            capabilities.soundCard?.setVolume(settings.soundCardVolumePercent)?.let { if (it < 0) failed += "sound card $it" }
            engine.setAudioMuted(settings.audioMuted)
            capabilities.keyboard?.setCapsLock(settings.capsLock)
            (capabilities.border?.show(settings.showBorder) as? SettingResult.Failed)?.let { failed += "border ${it.code}" }
            (capabilities.fastLoading?.set(settings.fastLoading) as? SettingResult.Failed)?.let { failed += "fast loading ${it.code}" }
            if (failed.isNotEmpty()) messages += "Settings failed: ${failed.joinToString()}"

            afterInit?.invoke(engine)?.let(messages::addAll)

            // After afterInit: loading a save state puts the disks in again,
            // which takes WRITE PROTECT from the file. Only turned on: off
            // would undo a disk the file itself makes read-only.
            val protect = capabilities.writeProtect
            val unprotected = start.protectedSlots.mapNotNull { slot ->
                when (val result = protect?.set(slot.id, true)) {
                    null -> "${slot.label} (this machine can't)"
                    is WriteProtectResult.Failed -> "${slot.label} ${result.code}"
                    // Staying on is what was asked.
                    WriteProtectResult.Set, is WriteProtectResult.StaysOn -> null
                }
            }
            if (unprotected.isNotEmpty()) messages += "Write protect failed: ${unprotected.joinToString()}"

            // Start in the pause state wanted right now (a menu or dialog may
            // have opened while booting), then run.
            engine.setPaused(pauseWanted())
            engine.run()
            messages
        }
        drivesAtStart = start.model.slots.mapTo(HashSet()) { it.id }
        alive = true
        emptyAtStart = start.model.slots.filter { it.onlyAtStart && it.id !in start.media }.mapTo(HashSet()) { it.id }
        resetStartsDisks = engine.capabilities.resetStartsMedia
        romChoice = start.romChoice
        // Pick up any pause change made while the thread was starting.
        applyPause()
        return StartResult.Started(warnings)
    }

    /**
     * Stops the running machine, if any. Call inside [exclusive]. Calls from
     * the UI side stop first; the native side then waits for any call
     * already inside the machine before tearing it down.
     */
    suspend fun stop() {
        val wasAlive = alive
        alive = false
        if (wasAlive) withContext(control) { engine.stop() }
    }

    /**
     * What RESET does with media in the slots [withMedia]. A reset doesn't
     * see media put in a slot of [emptyAtStart]: restart the machine then.
     * The IIgs always restarts ([resetStartsDisks]).
     */
    fun resetAction(running: Boolean, withMedia: Set<SlotId>): ResetAction = when {
        !running -> ResetAction.COLD_BOOT
        !resetStartsDisks -> ResetAction.RESTART
        withMedia.any { it in emptyAtStart } -> ResetAction.RESTART
        else -> ResetAction.WARM_RESET
    }

    suspend fun warmReset() = withContext(control) { engine.reset() }

    /**
     * The app is closing: no more calls from the UI side. On the control
     * thread, behind any start already in flight there, the machine stops
     * and then [afterStop] runs. It stops even when none is marked running:
     * a start cancelled mid-way may have made a machine without marking it.
     */
    fun abandon(afterStop: () -> Unit) {
        alive = false
        control.asExecutor().execute {
            engine.stop()
            afterStop()
        }
    }
}
