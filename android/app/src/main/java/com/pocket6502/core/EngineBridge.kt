package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.IigsRom
import com.pocket6502.words.ScreenArea

/**
 * The bridge the app talks to: forwards every call to the engine of the
 * machine started last, [AppleWinBridge] (II, II Plus, IIe) or
 * [KegsBridge] (IIgs). [nativeInit] picks the engine from its model;
 * switching stops the other one first, so only one ever runs.
 *
 * Calls before the first start go to AppleWin, as before the IIgs existed.
 * [KegsBridge] (and libkegs.so) is only touched once the IIgs is chosen: to
 * start it, or for its speed limits ([speedLimitsFor]).
 */
object EngineBridge : EmulatorBridgeApi {
    @Volatile
    var current: EmulatorBridgeApi = AppleWinBridge
        private set

    /** The engine that runs [modelId]. */
    fun engineFor(modelId: Int): EmulatorBridgeApi =
        if (modelId == AppleModel.IIGS.nativeId) KegsBridge else AppleWinBridge

    @Synchronized
    private fun select(modelId: Int): EmulatorBridgeApi {
        val engine = engineFor(modelId)
        if (engine !== current) {
            current.nativeStop()
            current = engine
        }
        return engine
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
    ): Int = select(appleModel).nativeInit(
        diskPath, disk2Path, hdPath, appleModel, romDirectoryPath,
        startFileName, startCommand, startDirectAddress, startDirectData, startDirectTsList, iigsRom
    )

    override fun nativeKeyDown(pressToken: Long, appleKey: Int) = current.nativeKeyDown(pressToken, appleKey)
    override fun nativeKeyUp(pressToken: Long) = current.nativeKeyUp(pressToken)
    override fun nativeReleaseAllKeys() = current.nativeReleaseAllKeys()
    override fun nativeSetCapsLock(enabled: Boolean) = current.nativeSetCapsLock(enabled)
    override fun nativeSetPaddleButtons(buttonMask: Int) = current.nativeSetPaddleButtons(buttonMask)
    override fun nativeSetAppleKeys(keyMask: Int) = current.nativeSetAppleKeys(keyMask)
    override fun nativeSetPaddleAxes(x: Float, y: Float) = current.nativeSetPaddleAxes(x, y)
    override fun nativeRun() = current.nativeRun()
    override fun nativeStop() = current.nativeStop()
    override fun nativeSetPaused(paused: Boolean) = current.nativeSetPaused(paused)
    override fun nativeReset() = current.nativeReset()
    override fun nativeSetSpeedPercent(percent: Int): Int = current.nativeSetSpeedPercent(percent)
    override fun nativeGetMinSpeedPercent(): Int = current.nativeGetMinSpeedPercent()
    override fun nativeGetMaxSpeedPercent(): Int = current.nativeGetMaxSpeedPercent()
    override fun speedLimitsFor(modelId: Int): IntRange = engineFor(modelId).speedLimitsFor(modelId)
    override fun frameSizeFor(modelId: Int, showBorder: Boolean): FrameSize =
        engineFor(modelId).frameSizeFor(modelId, showBorder)
    override fun nativeSetShowBorder(show: Boolean) = current.nativeSetShowBorder(show)
    override fun nativeSetAudioMuted(muted: Boolean) = current.nativeSetAudioMuted(muted)
    override fun nativeSetSpeakerVolume(percent: Int): Int = current.nativeSetSpeakerVolume(percent)
    override fun nativeSetMockingboardVolume(percent: Int): Int = current.nativeSetMockingboardVolume(percent)
    override fun nativeGetMockingboard(): Int = current.nativeGetMockingboard()
    override fun nativeSetMockingboard(on: Boolean): Int = current.nativeSetMockingboard(on)
    override fun nativeSetVideoMode(videoMode: Int): Int = current.nativeSetVideoMode(videoMode)
    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int =
        current.nativeCopyFrameToBitmap(bitmap, force)
    override fun nativeSnapshotFrame(): IntArray? = current.nativeSnapshotFrame()
    override fun nativeReadTextScreen(): IntArray? = current.nativeReadTextScreen()
    override val screenArea: ScreenArea get() = current.screenArea
    override fun nativeInsertDisk(path: String, drive: Int): Int = current.nativeInsertDisk(path, drive)
    override fun nativeEjectDisk(drive: Int): Int = current.nativeEjectDisk(drive)
    override fun nativeInsertHardDisk(path: String, drive: Int): Int = current.nativeInsertHardDisk(path, drive)
    override fun nativeEjectHardDisk(drive: Int): Int = current.nativeEjectHardDisk(drive)
    override fun nativeGetLastError(): String = current.nativeGetLastError()
    override fun nativeGetDiskActivity(): IntArray? = current.nativeGetDiskActivity()
    override fun nativeSetWriteProtect(drive: Int, on: Boolean): Int = current.nativeSetWriteProtect(drive, on)
    override fun nativeFlushDisks(): Int = current.nativeFlushDisks()
    override fun nativeSaveState(path: String): Int = current.nativeSaveState(path)
    override fun nativeLoadState(path: String): Int = current.nativeLoadState(path)
    override fun nativePasteText(keys: ByteArray): Int = current.nativePasteText(keys)
    override fun nativeCancelPaste() = current.nativeCancelPaste()
    override fun nativeGetPasteRemaining(): Int = current.nativeGetPasteRemaining()
    override fun nativeGetAutoStartResult(): Int = current.nativeGetAutoStartResult()
    override fun neutralizeCustomInput() = current.neutralizeCustomInput()
    override val mouseButtons: Int get() = current.mouseButtons
    override fun nativeMouseMove(dx: Int, dy: Int, down: Boolean) = current.nativeMouseMove(dx, dy, down)
    override fun nativeMouseSync() = current.nativeMouseSync()
}
