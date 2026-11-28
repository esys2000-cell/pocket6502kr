package com.rainbowdev.pocket.core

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
    /** The width over the height of one of [model]'s frame pixels on the machine's own screen; no machine needed. */
    fun pixelAspect(model: MachineModel): Float
    /** How this engine's frames for [model] draw each of its lines; no machine needed. */
    fun frameLines(model: MachineModel): FrameLines

    /**
     * Copies the latest frame straight into [bitmap] (ARGB_8888, reused across
     * frames). [force] delivers the current frame even if it was already delivered.
     */
    fun copyFrame(bitmap: Bitmap, force: Boolean): FrameCopy
    /** Non-consuming capture of the last presented frame, with its pixels' shape. */
    fun snapshotFrame(): ScreenGrab?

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

    /**
     * The machine stopped without being asked: its engine's process ended
     * (Android closed it while the app was in the background, or it crashed).
     * The picture stays as it was and every call fails until the next start.
     * An engine in the app's own process can't end without the app: always false.
     */
    val stoppedByItself: Boolean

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
