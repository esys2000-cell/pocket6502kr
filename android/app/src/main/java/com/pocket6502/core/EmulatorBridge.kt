package com.pocket6502.core

import android.graphics.Bitmap

interface EmulatorBridgeApi {
    fun nativeInit(
        diskPath: String?,
        disk2Path: String? = null,
        hdPath: String? = null,
        appleModel: Int = AppleModel.DEFAULT.nativeId,
        romDirectoryPath: String? = null
    ): Int
    fun nativeKeyDown(pressToken: Long, appleKey: Int)
    fun nativeKeyUp(pressToken: Long)
    fun nativeReleaseAllKeys()
    fun nativeSetCapsLock(enabled: Boolean)
    fun nativeSetPaddleButton(button: Int, pressed: Boolean)
    fun nativeSetPaddleButtons(buttonMask: Int)
    fun nativeSetPaddleAxes(x: Float, y: Float)
    fun nativeRun()
    fun nativeStop()
    fun nativeSetPaused(paused: Boolean)
    fun nativeReset()
    fun nativeGetApple2Model(): Int
    fun nativeSetSpeedPercent(percent: Int): Int
    fun nativeGetSpeedPercent(): Int
    /** Slowest and fastest set speed the core accepts (fixed; no machine needed). */
    fun nativeGetMinSpeedPercent(): Int
    fun nativeGetMaxSpeedPercent(): Int
    fun nativeSetAudioMuted(muted: Boolean)
    fun nativeGetAudioMuted(): Boolean
    fun nativeSetSpeakerVolume(percent: Int): Int
    fun nativeGetSpeakerVolume(): Int
    fun nativeSetMockingboardVolume(percent: Int): Int
    fun nativeGetMockingboardVolume(): Int
    fun nativeSetVideoMode(videoMode: Int): Int
    fun nativeGetVideoMode(): Int
    /**
     * Copies the latest frame straight into [bitmap] (ARGB_8888, reused across frames).
     * Returns (width shl 16) or height when copied, 0 when there is no frame to
     * deliver, or -((width shl 16) or height) when [bitmap] is the wrong size; recreate
     * it at that size and retry. [force] delivers the current frame even if it was
     * already delivered.
     */
    fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int
    /** Non-consuming capture: [width, height, pixels...] of the last presented frame. */
    fun nativeSnapshotFrame(): IntArray?
    fun nativeGetWidth(): Int
    fun nativeGetHeight(): Int
    fun nativeInsertDisk(path: String, drive: Int = 1): Int
    fun nativeEjectDisk(drive: Int = 1): Int
    fun nativeInsertHardDisk(path: String, drive: Int = 1): Int
    fun nativeEjectHardDisk(drive: Int = 1): Int
    fun nativeGetLastError(): String
    fun nativeGetDebugInfo(): String
    fun nativeGetDiskActivity(): IntArray?
    /**
     * Writes any pending floppy track and flushes buffered image writes so the
     * working disk files on storage are current. Returns 0 on success.
     */
    fun nativeFlushDisks(): Int
    /**
     * Saves the machine state to [path]. Returns 0 on success; on failure the
     * reason is in [nativeGetLastError] and no file is left at [path].
     */
    fun nativeSaveState(path: String): Int
    /**
     * Loads a machine state. Returns 0 on success; on failure the reason is in
     * [nativeGetLastError] (the machine may have been power-cycled).
     */
    fun nativeLoadState(path: String): Int
    /** Starts typing [keys] (Apple key codes) into the machine. Returns the count, or <0. */
    fun nativePasteText(keys: ByteArray): Int = -1
    fun nativeCancelPaste() = Unit
    /** Pasted characters not yet taken by the program, or -1 when no paste is running. */
    fun nativeGetPasteRemaining(): Int = -1
    fun neutralizeCustomInput()
}

object EmulatorBridge : EmulatorBridgeApi {
    init {
        System.loadLibrary("pocket6502")
    }

    external override fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?
    ): Int
    external override fun nativeKeyDown(pressToken: Long, appleKey: Int)
    external override fun nativeKeyUp(pressToken: Long)
    external override fun nativeReleaseAllKeys()
    external override fun nativeSetCapsLock(enabled: Boolean)
    external override fun nativeSetPaddleButton(button: Int, pressed: Boolean)
    external override fun nativeSetPaddleButtons(buttonMask: Int)
    external override fun nativeSetPaddleAxes(x: Float, y: Float)
    external override fun nativeRun()
    external override fun nativeStop()
    external override fun nativeSetPaused(paused: Boolean)
    external override fun nativeReset()
    external override fun nativeGetApple2Model(): Int
    external override fun nativeSetSpeedPercent(percent: Int): Int
    external override fun nativeGetSpeedPercent(): Int
    external override fun nativeGetMinSpeedPercent(): Int
    external override fun nativeGetMaxSpeedPercent(): Int
    external override fun nativeSetAudioMuted(muted: Boolean)
    external override fun nativeGetAudioMuted(): Boolean
    external override fun nativeSetSpeakerVolume(percent: Int): Int
    external override fun nativeGetSpeakerVolume(): Int
    external override fun nativeSetMockingboardVolume(percent: Int): Int
    external override fun nativeGetMockingboardVolume(): Int
    external override fun nativeSetVideoMode(videoMode: Int): Int
    external override fun nativeGetVideoMode(): Int
    external override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int
    external override fun nativeSnapshotFrame(): IntArray?
    external override fun nativeGetWidth(): Int
    external override fun nativeGetHeight(): Int
    external override fun nativeInsertDisk(path: String, drive: Int): Int
    external override fun nativeEjectDisk(drive: Int): Int
    external override fun nativeInsertHardDisk(path: String, drive: Int): Int
    external override fun nativeEjectHardDisk(drive: Int): Int
    external override fun nativeGetLastError(): String
    external override fun nativeGetDebugInfo(): String
    external override fun nativeGetDiskActivity(): IntArray?
    external override fun nativeFlushDisks(): Int

    external override fun nativeSaveState(path: String): Int
    external override fun nativeLoadState(path: String): Int

    external override fun nativePasteText(keys: ByteArray): Int
    external override fun nativeCancelPaste()
    external override fun nativeGetPasteRemaining(): Int

    override fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
    }
}
