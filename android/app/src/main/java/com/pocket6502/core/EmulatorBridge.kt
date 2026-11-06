package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.IigsRom
import com.pocket6502.words.ScreenArea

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
        startDirectTsList: ByteArray? = null,
        /** The ROM a IIgs starts on (null: [IigsRom.auto]); the Apple II has none to choose. */
        iigsRom: IigsRom? = null
    ): Int
    fun nativeKeyDown(pressToken: Long, appleKey: Int)
    fun nativeKeyUp(pressToken: Long)
    fun nativeReleaseAllKeys()
    fun nativeSetCapsLock(enabled: Boolean)
    fun nativeSetPaddleButtons(buttonMask: Int)
    /**
     * Open Apple (bit 0) and Solid Apple (bit 1) held as keys, apart from the
     * fire buttons in [nativeSetPaddleButtons]. The IIe wires both to the same
     * button inputs; the IIgs has them as its Command and Option keys.
     */
    fun nativeSetAppleKeys(keyMask: Int)
    fun nativeSetPaddleAxes(x: Float, y: Float)
    fun nativeRun()
    fun nativeStop()
    fun nativeSetPaused(paused: Boolean)
    fun nativeReset()
    /**
     * Percent of the machine's stock speed (see [MachineSpeeds]). Returns
     * the percent now running, or < 0 if refused.
     */
    fun nativeSetSpeedPercent(percent: Int): Int
    /** Slowest and fastest set speed the core accepts (fixed; no machine needed). */
    fun nativeGetMinSpeedPercent(): Int
    fun nativeGetMaxSpeedPercent(): Int
    /**
     * The set speeds the engine that runs [modelId] accepts. One engine: its
     * own; [EngineBridge] asks the engine of that model, running or not.
     */
    fun speedLimitsFor(modelId: Int): IntRange = nativeGetMinSpeedPercent()..nativeGetMaxSpeedPercent()
    /**
     * The frames the engine that runs [modelId] draws; like [speedLimitsFor],
     * running or not. [showBorder] is VIEW → BORDER ([nativeSetShowBorder]):
     * smaller frames without it, on an engine that has one.
     */
    fun frameSizeFor(modelId: Int, showBorder: Boolean): FrameSize = FrameSize.APPLE_II
    /**
     * VIEW → BORDER: frames from now on show the screen's border, or only
     * the screen. The IIgs has one ([AppleModel.hasBorder]); AppleWin's
     * frame is the screen alone, so it ignores this.
     */
    fun nativeSetShowBorder(show: Boolean) = Unit
    fun nativeSetAudioMuted(muted: Boolean)
    fun nativeSetSpeakerVolume(percent: Int): Int
    fun nativeSetMockingboardVolume(percent: Int): Int
    /**
     * A Mockingboard that can be switched ([AppleModel.Mockingboard.CONTROL_PANEL],
     * the IIgs's slot 4): 1 on, 0 off, -1 not known (no IIgs has run yet)
     * or nothing to switch (AppleWin's is always there).
     */
    fun nativeGetMockingboard(): Int = -1
    /** Switches it, from the next power-on (not a reset). Returns 0, or < 0 if it can't be. */
    fun nativeSetMockingboard(on: Boolean): Int = -1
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
    /** Where the Apple's screen sits in this engine's frame (WORDS maps taps with it). */
    val screenArea: ScreenArea get() = ScreenArea.WHOLE
    fun nativeInsertDisk(path: String, drive: Int = 1): Int
    fun nativeEjectDisk(drive: Int = 1): Int
    fun nativeInsertHardDisk(path: String, drive: Int = 1): Int
    fun nativeEjectHardDisk(drive: Int = 1): Int
    fun nativeGetLastError(): String
    /**
     * The drive pill: [D1 status, D2 status, active drive (1/2), its track,
     * D1 protected, D2 protected, its side] (DiskStatusCodes; protected 0/1;
     * side 0/1 on a two-sided 3.5" drive, -1 or absent for a 5.25" one), or
     * null when nothing is running.
     */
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
     * Saves the machine state to [path]: a [SaveStateResult]. On failure the
     * reason is in [nativeGetLastError] and no file is left at [path].
     */
    fun nativeSaveState(path: String): Int
    /**
     * Loads a machine state: a [SaveStateResult]. On failure the reason is in
     * [nativeGetLastError] (AppleWin may have power-cycled the machine; the
     * IIgs is left as it was).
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

    /**
     * The machine's mouse buttons: 0 when it has no mouse ([nativeMouseMove]
     * and [nativeMouseSync] then do nothing), 1 for the IIgs. [nativeMouseMove]
     * carries one button; a machine with two would widen it to a mask.
     */
    val mouseButtons: Int get() = 0
    /** Touchpad: moves the pointer by [dx], [dy] (IIgs 640×400 pixels) with the button [down]. */
    fun nativeMouseMove(dx: Int, dy: Int, down: Boolean) = Unit
    /** A finger touched the touchpad: the pointer starts from where the machine shows it. */
    fun nativeMouseSync() = Unit
}

/**
 * What [EmulatorBridgeApi.nativeSaveState] and [EmulatorBridgeApi.nativeLoadState]
 * return, from both engines (jni_disks.cpp and jni_kegs.c name the same
 * values: SaveStateResult there).
 */
object SaveStateResult {
    const val OK = 0
    const val NOT_RUNNING = -1
    /** The path is empty, or (a load) there's no file there. */
    const val NO_FILE = -2
    /** The engine refused: the reason is in nativeGetLastError. */
    const val REFUSED = -3
    /** A save the file system wouldn't take (AppleWin). */
    const val NOT_WRITTEN = -4
}

object AppleWinBridge : EmulatorBridgeApi {
    init {
        System.loadLibrary("pocket6502")
    }

    override fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?,
        startFileName: String?,
        startCommand: Int,
        startDirectAddress: Int,
        startDirectData: ByteArray?,
        startDirectTsList: ByteArray?,
        iigsRom: IigsRom?
    ): Int = initAppleWin(
        diskPath, disk2Path, hdPath, appleModel, romDirectoryPath,
        startFileName, startCommand, startDirectAddress, startDirectData, startDirectTsList
    )

    /** AppleWin's start (`nativeInit` in its JNI): [nativeInit] without the IIgs's ROM choice. */
    @JvmName("nativeInit")
    private external fun initAppleWin(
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
    external override fun nativeSetAppleKeys(keyMask: Int)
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
        nativeSetAppleKeys(0)
    }
}
