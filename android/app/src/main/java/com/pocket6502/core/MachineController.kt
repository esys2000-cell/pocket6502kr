package com.pocket6502.core

import com.pocket6502.roms.IigsRom
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Everything that wants the emulator paused says so with a reason. */
enum class PauseReason {
    /** The app is in the background. */
    BACKGROUND,
    /** A dialog, overlay, editor or menu is showing. */
    UI,
    /** The toolbar menu is open. */
    MENU
}

/** What a machine is started with. Paths are local files (DiskSlotManager's working copies). */
data class MachineConfig(
    /** The working copy in each slot that has media. */
    val media: Map<SlotId, String>,
    val modelId: Int,
    val romDirectory: String?,
    val videoModeIndex: Int,
    val speedPercent: Int,
    val speakerVolumePercent: Int,
    val mockingboardVolumePercent: Int,
    val audioMuted: Boolean,
    /** START A PROGRAM: the file to start instead of the disk's menu, for this boot only. */
    val autoStart: AutoStart.Target? = null,
    /** The drives whose disk the user write-protected (inserting a disk reads it from the file instead). */
    val writeProtected: List<MediaSlot> = emptyList(),
    /**
     * The app's CAPS LOCK ([com.pocket6502.input.KeyInputHandler.capsLockActive]),
     * given to every new machine: a new IIgs starts with its CAPS LOCK key up,
     * and programs that read the key ($C025) must see what the app shows.
     */
    val capsLock: Boolean = true,
    /** VIEW → BORDER ([EmulatorBridgeApi.nativeSetShowBorder]). */
    val showBorder: Boolean = true,
    /** The ROM the IIgs starts on (already chosen: [IigsRom.auto] when no game did); null on the Apple II. */
    val iigsRom: IigsRom? = null
)

sealed class StartResult {
    /** Running; [warnings] are worth telling the user (a setting that failed, a save state that didn't load). */
    data class Started(val warnings: List<String>) : StartResult()
    /** No machine: [error] is the native reason. */
    data class Failed(val error: String) : StartResult()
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
 * a fake [bridge].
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
    private val bridge: EmulatorBridgeApi,
    private val control: CoroutineDispatcher
) {
    private val ops = Mutex()

    /**
     * The set speeds [model]'s engine accepts. The engines own them
     * (jni_lifecycle.cpp from AppleWin's SPEED_MAX; kegs_machine.h); they
     * never change, and asking needs no machine running.
     */
    fun speedLimits(model: MachineModel): IntRange = bridge.speedLimitsFor(model.storedId)

    /** The frames [model]'s engine draws (the picture's shape), with or without its border; no machine needed, like [speedLimits]. */
    fun frameSize(model: AppleModel, showBorder: Boolean): FrameSize =
        bridge.frameSizeFor(model.nativeId, showBorder)

    /** The running engine's frames, for the screen. */
    val frames = FrameSource(bridge::nativeCopyFrameToBitmap)

    /** A machine is running and safe to call. */
    @Volatile
    var alive = false
        private set

    /**
     * The slots the running machine was started with media in. Media put in
     * a [MediaSlot.onlyAtStart] slot since then needs a restart (see [resetAction]).
     */
    @Volatile
    var startedWith: Set<SlotId> = emptySet()
        private set

    /**
     * False on the IIgs: KEGS's reset is the IIgs's Ctrl-Reset, which goes
     * back to what's running instead of starting the disks (AppleWin's
     * reset starts them). So RESET and BOOT restart the IIgs instead.
     */
    @Volatile
    var resetStartsDisks = true
        private set

    /**
     * The IIgs ROM the last machine started on: null on the Apple II.
     * Kept after it stops, so starting again from the drives stays on it.
     */
    @Volatile
    var iigsRom: IigsRom? = null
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
            if (alive) bridge.nativeSetPaused(pauseReasons.isNotEmpty() || pauseHolds > 0)
        }
    }

    // --- Lifecycle ---

    /** Runs [block] with no other machine operation in flight. */
    suspend fun <T> exclusive(block: suspend () -> T): T = ops.withLock { block() }

    /** Runs [block] on the control thread. */
    suspend fun <T> onControl(block: EmulatorBridgeApi.() -> T): T = withContext(control) { bridge.block() }

    /** Runs [block] now if a machine is running; null if not. For quick calls (a setting changed). */
    fun <T> ifAlive(block: EmulatorBridgeApi.() -> T): T? = if (alive) bridge.block() else null

    /**
     * Starts a machine with [config], replacing any running one. [afterInit]
     * runs on the control thread after the settings are applied and before
     * the first frame (to load a save state); it returns warnings. Call
     * inside [exclusive].
     */
    suspend fun start(config: MachineConfig, afterInit: (EmulatorBridgeApi.() -> List<String>)? = null): StartResult {
        if (alive) stop()
        val result = withContext(control) {
            // A binary file on a loader disk starts without DOS; the disk is read here, off the UI thread.
            val direct = AutoStart.withoutDos(config.media[AppleSlots.D1.id]?.let(::File), config.autoStart)
            bridge.nativeInit(
                diskPath = config.media[AppleSlots.D1.id],
                disk2Path = config.media[AppleSlots.D2.id],
                hdPath = config.media[AppleSlots.HD.id],
                appleModel = config.modelId,
                romDirectoryPath = config.romDirectory,
                startFileName = config.autoStart?.file,
                startCommand = config.autoStart?.command ?: 0,
                startDirectAddress = direct?.address ?: 0,
                startDirectData = direct?.data,
                startDirectTsList = direct?.tsList,
                iigsRom = config.iigsRom
            )
        }
        if (result != 0) return StartResult.Failed(bridge.nativeGetLastError())

        val warnings = withContext(control) {
            val messages = mutableListOf<String>()
            val failed = mutableListOf<String>()
            bridge.nativeSetVideoMode(config.videoModeIndex).let { if (it < 0) failed += "video $it" }
            bridge.nativeSetSpeedPercent(config.speedPercent).let { if (it < 0) failed += "speed $it" }
            bridge.nativeSetSpeakerVolume(config.speakerVolumePercent).let { if (it < 0) failed += "speaker $it" }
            bridge.nativeSetMockingboardVolume(config.mockingboardVolumePercent).let { if (it < 0) failed += "Mockingboard $it" }
            bridge.nativeSetAudioMuted(config.audioMuted)
            bridge.nativeSetCapsLock(config.capsLock)
            bridge.nativeSetShowBorder(config.showBorder)
            if (failed.isNotEmpty()) messages += "Settings failed: ${failed.joinToString()}"

            afterInit?.invoke(bridge)?.let(messages::addAll)

            // After afterInit: loading a save state puts the disks in again,
            // which takes WRITE PROTECT from the file. Only turned on: off
            // would undo a disk the file itself makes read-only.
            val unprotected = config.writeProtected.mapNotNull { slot ->
                bridge.nativeSetWriteProtect(slot.id.number, true).takeIf { it < 0 }?.let { "${slot.label} $it" }
            }
            if (unprotected.isNotEmpty()) messages += "Write protect failed: ${unprotected.joinToString()}"

            // Start in the pause state wanted right now (a menu or dialog may
            // have opened while booting), then run.
            bridge.nativeSetPaused(pauseWanted())
            bridge.nativeRun()
            messages
        }
        alive = true
        startedWith = config.media.keys
        resetStartsDisks = config.modelId != AppleModel.IIGS.nativeId
        iigsRom = config.iigsRom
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
        if (wasAlive) withContext(control) { bridge.nativeStop() }
    }

    /**
     * What RESET does. [newStartOnlyMedia]: a [MediaSlot.onlyAtStart] slot
     * holds media the machine wasn't started with (not in [startedWith]), so
     * a reset wouldn't see it: restart the machine then. The IIgs always
     * restarts ([resetStartsDisks]).
     */
    fun resetAction(running: Boolean, newStartOnlyMedia: Boolean): ResetAction = when {
        !running -> ResetAction.COLD_BOOT
        !resetStartsDisks -> ResetAction.RESTART
        newStartOnlyMedia -> ResetAction.RESTART
        else -> ResetAction.WARM_RESET
    }

    suspend fun warmReset() = withContext(control) { bridge.nativeReset() }

    /** The app is closing: no more calls from the UI side. The caller queues the native stop. */
    fun abandon() {
        alive = false
    }
}
