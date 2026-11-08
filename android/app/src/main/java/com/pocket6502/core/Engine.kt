package com.pocket6502.core

import android.graphics.Bitmap

/**
 * What every engine does. What only some do is in [capabilities]. Calls go
 * through [MachineController] (its control thread or [MachineController.ifAlive]);
 * the input, paste and poll calls come straight from their owners, and frames
 * from the render thread ([FrameSource]).
 */
interface Engine {
    /** Starts a machine as [start] says. */
    fun start(start: EngineStart): EngineStartResult
    fun run()
    fun stop()
    fun setPaused(paused: Boolean)
    fun reset()

    /** Percent of the machine's stock speed ([MachineSpeeds]): the percent now running, or < 0 if refused. */
    fun setSpeedPercent(percent: Int): Int
    /** The set speeds this engine accepts for [model]; fixed, and asking needs no machine running. */
    fun speedLimits(model: MachineModel): IntRange
    /** The frames this engine draws for [model], with or without its border; no machine needed. */
    fun frameSize(model: MachineModel, showBorder: Boolean): FrameSize

    /**
     * Copies the latest frame straight into [bitmap] (ARGB_8888, reused across frames).
     * Returns (width shl 16) or height when copied, 0 when there is no frame to
     * deliver, or -((width shl 16) or height) when [bitmap] is the wrong size; recreate
     * it at that size and retry. [force] delivers the current frame even if it was
     * already delivered.
     */
    fun copyFrame(bitmap: Bitmap, force: Boolean): Int
    /** Non-consuming capture: [width, height, pixels...] of the last presented frame. */
    fun snapshotFrame(): IntArray?

    fun setAudioMuted(muted: Boolean)
    /** The machine's own sound (the Apple's speaker; on the IIgs, the overall volume). */
    fun setVolume(percent: Int): Int

    /** Puts the file at [path] in [slot]: 0, or < 0 with the reason in [lastError]. */
    fun insert(slot: SlotId, path: String): Int
    fun eject(slot: SlotId): Int
    /** Writes anything pending, so the working copies on storage are current. 0 on success. */
    fun flushMedia(): Int

    /** On failure no file is left at [path]. */
    fun saveState(path: String): SaveStateResult
    /** On failure the machine runs on as it was. */
    fun loadState(path: String): SaveStateResult

    fun lastError(): String

    /** Lets go of every key, button and stick the app holds down. */
    fun releaseAllInput()

    /** What this engine can do besides. */
    val capabilities: Capabilities
}

/** How [Engine.start] went. */
sealed interface EngineStartResult {
    data object Started : EngineStartResult
    data class NotStarted(val problem: StartProblem) : EngineStartResult
}

/** Why a machine didn't start. */
sealed interface StartProblem {
    /** A ROM the user supplies isn't there: any one of [anyOf] (file names) would do. */
    data class MissingRom(val anyOf: List<String>) : StartProblem
    /** Anything else, as the engine words it. */
    data class Failed(val reason: String) : StartProblem
}

/** How [Engine.saveState] or [Engine.loadState] went. */
sealed interface SaveStateResult {
    data object Done : SaveStateResult
    sealed interface Failed : SaveStateResult
    data object NotRunning : Failed
    /** The path is empty, or (a load) there's no file there. */
    data object NoFile : Failed
    /** The engine refused (a damaged file, one from a newer version); [reason] as it words it, empty when it gave none. */
    data class Refused(val reason: String) : Failed
    /** A save the file system wouldn't take; [reason] as for [Refused]. */
    data class NotWritten(val reason: String) : Failed
}

/**
 * The save-state codes both Apple engines' native sides return
 * (jni_disks.cpp and jni_kegs.c: keep the three the same).
 */
internal object NativeSaveState {
    fun result(code: Int, lastError: () -> String): SaveStateResult = when (code) {
        OK -> SaveStateResult.Done
        NOT_RUNNING -> SaveStateResult.NotRunning
        NO_FILE -> SaveStateResult.NoFile
        NOT_WRITTEN -> SaveStateResult.NotWritten(lastError())
        else -> SaveStateResult.Refused(lastError())
    }

    private const val OK = 0
    private const val NOT_RUNNING = -1
    private const val NO_FILE = -2
    private const val NOT_WRITTEN = -4
}
