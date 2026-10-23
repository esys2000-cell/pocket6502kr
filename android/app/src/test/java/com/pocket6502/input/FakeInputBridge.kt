package com.pocket6502.input

import android.graphics.Bitmap
import com.pocket6502.core.EmulatorBridgeApi

/**
 * Records the input calls a [KeyInputHandler] makes, so tests can check
 * them without the native library. Everything else is a harmless no-op.
 */
class FakeInputBridge : EmulatorBridgeApi {
    sealed interface Call {
        data class KeyDown(val token: Long, val appleKey: Int) : Call
        data class KeyUp(val token: Long) : Call
        data class CapsLock(val enabled: Boolean) : Call
        data class PaddleButtons(val mask: Int) : Call
        data class PaddleAxes(val x: Float, val y: Float) : Call
        data object ReleaseAll : Call
    }

    val calls = mutableListOf<Call>()

    override fun nativeKeyDown(pressToken: Long, appleKey: Int) {
        calls += Call.KeyDown(pressToken, appleKey)
    }
    override fun nativeKeyUp(pressToken: Long) { calls += Call.KeyUp(pressToken) }
    override fun nativeReleaseAllKeys() { calls += Call.ReleaseAll }
    override fun nativeSetCapsLock(enabled: Boolean) { calls += Call.CapsLock(enabled) }
    override fun nativeSetPaddleButton(button: Int, pressed: Boolean) = Unit
    override fun nativeSetPaddleButtons(buttonMask: Int) { calls += Call.PaddleButtons(buttonMask) }
    override fun nativeSetPaddleAxes(x: Float, y: Float) { calls += Call.PaddleAxes(x, y) }
    override fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
    }

    // Not used by KeyInputHandler.
    override fun nativeInit(
        diskPath: String?,
        disk2Path: String?,
        hdPath: String?,
        appleModel: Int,
        romDirectoryPath: String?
    ): Int = 0
    override fun nativeRun() = Unit
    override fun nativeStop() = Unit
    override fun nativeSetPaused(paused: Boolean) = Unit
    override fun nativeReset() = Unit
    override fun nativeGetApple2Model(): Int = 0
    override fun nativeSetSpeedPercent(percent: Int): Int = percent
    override fun nativeGetSpeedPercent(): Int = 100
    override fun nativeGetMinSpeedPercent(): Int = 50
    override fun nativeGetMaxSpeedPercent(): Int = 390
    override fun nativeSetAudioMuted(muted: Boolean) = Unit
    override fun nativeGetAudioMuted(): Boolean = false
    override fun nativeSetSpeakerVolume(percent: Int): Int = percent
    override fun nativeGetSpeakerVolume(): Int = 100
    override fun nativeSetMockingboardVolume(percent: Int): Int = percent
    override fun nativeGetMockingboardVolume(): Int = 100
    override fun nativeSetVideoMode(videoMode: Int): Int = videoMode
    override fun nativeGetVideoMode(): Int = 0
    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int = 0
    override fun nativeSnapshotFrame(): IntArray? = null
    override fun nativeGetWidth(): Int = 0
    override fun nativeGetHeight(): Int = 0
    override fun nativeInsertDisk(path: String, drive: Int): Int = 0
    override fun nativeEjectDisk(drive: Int): Int = 0
    override fun nativeInsertHardDisk(path: String, drive: Int): Int = 0
    override fun nativeEjectHardDisk(drive: Int): Int = 0
    override fun nativeGetLastError(): String = ""
    override fun nativeGetDebugInfo(): String = ""
    override fun nativeGetDiskActivity(): IntArray? = null
    override fun nativeFlushDisks(): Int = 0
    override fun nativeSaveState(path: String): Int = 0
    override fun nativeLoadState(path: String): Int = 0
}
