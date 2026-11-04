package com.pocket6502.core

import android.graphics.Bitmap

interface EmulatorBridgeApi {
    fun nativeInit(
        diskPath: String?,
        disk2Path: String? = null,
        hdPath: String? = null,
        appleModel: Int = AppleModel.DEFAULT.nativeId,
        romDirectoryPath: String? = null,
        /**
         * START A PROGRAM: the DOS 3.3 file to start instead of the disk's
         * greeting program, for this boot only (null: boot normally), and
         * its command ([AutoStart.command]).
         */
        startFileName: String? = null,
        startCommand: Int = 0,
        /**
         * START A PROGRAM without DOS ([AutoStart.withoutDos]): the binary
         * file's bytes to load at [startDirectAddress] and jump to, with its
         * first track/sector list; null: [startFileName] goes through DOS.
         */
        startDirectAddress: Int = 0,
        startDirectData: ByteArray? = null,
        startDirectTsList: ByteArray? = null
    ): Int
    fun nativeKeyDown(pressToken: Long, appleKey: Int)
    fun nativeKeyUp(pressToken: Long)
    fun nativeReleaseAllKeys()
    fun nativeSetCapsLock(enabled: Boolean)
    fun nativeSetPaddleButtons(buttonMask: Int)
    fun nativeSetPaddleAxes(x: Float, y: Float)
    fun nativeRun()
    fun nativeStop()
    fun nativeSetPaused(paused: Boolean)
    fun nativeReset()
    fun nativeSetSpeedPercent(percent: Int): Int
    /** Slowest and fastest set speed the core accepts (fixed; no machine needed). */
    fun nativeGetMinSpeedPercent(): Int
    fun nativeGetMaxSpeedPercent(): Int
    fun nativeSetAudioMuted(muted: Boolean)
    fun nativeSetSpeakerVolume(percent: Int): Int
    fun nativeSetMockingboardVolume(percent: Int): Int
    fun nativeSetVideoMode(videoMode: Int): Int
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
    /** WORDS: [flags, columns, 24 × columns screen bytes] of the text screen ([AppleTextScreen]). */
    fun nativeReadTextScreen(): IntArray? = null
    fun nativeInsertDisk(path: String, drive: Int = 1): Int
    fun nativeEjectDisk(drive: Int = 1): Int
    fun nativeInsertHardDisk(path: String, drive: Int = 1): Int
    fun nativeEjectHardDisk(drive: Int = 1): Int
    fun nativeGetLastError(): String
    fun nativeGetDiskActivity(): IntArray?
    /**
     * Write-protects (or unprotects) the floppy in drive 1 or 2 until it's
     * ejected or swapped. Returns 0 on success, -3 when the drive is empty.
     */
    fun nativeSetWriteProtect(drive: Int, on: Boolean): Int = -1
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
    /** START A PROGRAM's outcome for the running boot: an [AutoStart.Result] code. */
    fun nativeGetAutoStartResult(): Int = AutoStart.Result.NONE.code
    fun neutralizeCustomInput()

    /** The machine has a mouse (the IIgs); [nativeMouseMove] and [nativeMouseSync] do nothing otherwise. */
    val hasMouse: Boolean get() = false
    /** Touchpad: moves the pointer by [dx], [dy] (IIgs 640×400 pixels) with the button [down]. */
    fun nativeMouseMove(dx: Int, dy: Int, down: Boolean) = Unit
    /** A finger touched the touchpad: the pointer starts from where the machine shows it. */
    fun nativeMouseSync() = Unit
}

object AppleWinBridge : EmulatorBridgeApi {
    init {
        System.loadLibrary("pocket6502")
    }

    external override fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?,
        startFileName: String?,
        startCommand: Int,
        startDirectAddress: Int,
        startDirectData: ByteArray?,
        startDirectTsList: ByteArray?
    ): Int
    external override fun nativeKeyDown(pressToken: Long, appleKey: Int)
    external override fun nativeKeyUp(pressToken: Long)
    external override fun nativeReleaseAllKeys()
    external override fun nativeSetCapsLock(enabled: Boolean)
    external override fun nativeSetPaddleButtons(buttonMask: Int)
    external override fun nativeSetPaddleAxes(x: Float, y: Float)
    external override fun nativeRun()
    external override fun nativeStop()
    external override fun nativeSetPaused(paused: Boolean)
    external override fun nativeReset()
    external override fun nativeSetSpeedPercent(percent: Int): Int
    external override fun nativeGetMinSpeedPercent(): Int
    external override fun nativeGetMaxSpeedPercent(): Int
    external override fun nativeSetAudioMuted(muted: Boolean)
    external override fun nativeSetSpeakerVolume(percent: Int): Int
    external override fun nativeSetMockingboardVolume(percent: Int): Int
    external override fun nativeSetVideoMode(videoMode: Int): Int
    external override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int
    external override fun nativeSnapshotFrame(): IntArray?
    external override fun nativeReadTextScreen(): IntArray?
    external override fun nativeInsertDisk(path: String, drive: Int): Int
    external override fun nativeEjectDisk(drive: Int): Int
    external override fun nativeInsertHardDisk(path: String, drive: Int): Int
    external override fun nativeEjectHardDisk(drive: Int): Int
    external override fun nativeGetLastError(): String
    external override fun nativeGetDiskActivity(): IntArray?
    external override fun nativeSetWriteProtect(drive: Int, on: Boolean): Int
    external override fun nativeFlushDisks(): Int

    external override fun nativeSaveState(path: String): Int
    external override fun nativeLoadState(path: String): Int

    external override fun nativePasteText(keys: ByteArray): Int
    external override fun nativeCancelPaste()
    external override fun nativeGetPasteRemaining(): Int
    external override fun nativeGetAutoStartResult(): Int

    override fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
    }
}
