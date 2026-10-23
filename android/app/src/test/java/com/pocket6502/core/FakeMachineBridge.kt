package com.pocket6502.core

import android.graphics.Bitmap

/**
 * A pretend emulator for MachineController tests: records the lifecycle calls
 * made and on which thread, and can be told to fail a start.
 */
class FakeMachineBridge : EmulatorBridgeApi {
    val calls = mutableListOf<String>()
    val threads = mutableListOf<String>()
    var initResult = 0
    var lastError = ""
    var paused: Boolean? = null
    var running = false
    var initHdPath: String? = null

    private fun record(call: String) {
        calls += call
        threads += Thread.currentThread().name
    }

    override fun nativeInit(diskPath: String?, disk2Path: String?, hdPath: String?, appleModel: Int, romDirectoryPath: String?): Int {
        record("init")
        initHdPath = hdPath
        return initResult
    }
    override fun nativeRun() { record("run"); running = true }
    override fun nativeStop() { record("stop"); running = false }
    override fun nativeSetPaused(paused: Boolean) { record("paused=$paused"); this.paused = paused }
    override fun nativeReset() = record("reset")
    override fun nativeGetLastError(): String = lastError
    override fun nativeSetVideoMode(videoMode: Int): Int = 0.also { record("video") }
    override fun nativeSetSpeedPercent(percent: Int): Int = percent.also { record("speed") }
    override fun nativeSetSpeakerVolume(percent: Int): Int = percent.also { record("speaker") }
    override fun nativeSetMockingboardVolume(percent: Int): Int = percent.also { record("mockingboard") }
    override fun nativeSetAudioMuted(muted: Boolean) = record("muted")
    override fun nativeLoadState(path: String): Int = 0.also { record("loadState") }

    // Not part of the machine's life.
    override fun nativeKeyDown(pressToken: Long, appleKey: Int) = Unit
    override fun nativeKeyUp(pressToken: Long) = Unit
    override fun nativeReleaseAllKeys() = Unit
    override fun nativeSetCapsLock(enabled: Boolean) = Unit
    override fun nativeSetPaddleButton(button: Int, pressed: Boolean) = Unit
    override fun nativeSetPaddleButtons(buttonMask: Int) = Unit
    override fun nativeSetPaddleAxes(x: Float, y: Float) = Unit
    override fun nativeGetApple2Model(): Int = 0
    override fun nativeGetSpeedPercent(): Int = 100
    override fun nativeGetMinSpeedPercent(): Int = 50
    override fun nativeGetMaxSpeedPercent(): Int = 390
    override fun nativeGetAudioMuted(): Boolean = false
    override fun nativeGetSpeakerVolume(): Int = 100
    override fun nativeGetMockingboardVolume(): Int = 100
    override fun nativeGetVideoMode(): Int = 0
    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int = 0
    override fun nativeSnapshotFrame(): IntArray? = null
    override fun nativeGetWidth(): Int = 0
    override fun nativeGetHeight(): Int = 0
    override fun nativeInsertDisk(path: String, drive: Int): Int = 0
    override fun nativeEjectDisk(drive: Int): Int = 0
    override fun nativeInsertHardDisk(path: String, drive: Int): Int = 0
    override fun nativeEjectHardDisk(drive: Int): Int = 0
    override fun nativeGetDebugInfo(): String = ""
    override fun nativeGetDiskActivity(): IntArray? = null
    override fun nativeFlushDisks(): Int = 0
    override fun nativeSaveState(path: String): Int = 0
    override fun neutralizeCustomInput() = Unit
}
