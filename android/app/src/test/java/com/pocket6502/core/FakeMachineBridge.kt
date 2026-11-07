package com.pocket6502.core

import android.graphics.Bitmap
import com.pocket6502.roms.IigsRom
import com.pocket6502.words.ScreenArea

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

    var initStartFile: String? = null
    var initStartCommand = 0
    var initDirectAddress = 0
    var initDirectData: ByteArray? = null
    /** The IIgs ROM the last machine was started on. */
    var initIigsRom: IigsRom? = null
    override fun nativeInit(
        diskPath: String?, disk2Path: String?, hdPath: String?, appleModel: Int, romDirectoryPath: String?,
        startFileName: String?, startCommand: Int,
        startDirectAddress: Int, startDirectData: ByteArray?, startDirectTsList: ByteArray?,
        iigsRom: IigsRom?
    ): Int {
        record("init")
        initHdPath = hdPath
        initStartFile = startFileName
        initStartCommand = startCommand
        initDirectAddress = startDirectAddress
        initDirectData = startDirectData
        initIigsRom = iigsRom
        return initResult
    }
    override fun nativeRun() { record("run"); running = true }
    override fun nativeStop() { record("stop"); running = false }
    /** When set, the next nativeSetPaused(true) waits here until it's counted down. */
    @Volatile var pauseGate: java.util.concurrent.CountDownLatch? = null
    /** Counted down when a call has reached [pauseGate]. */
    val atPauseGate = java.util.concurrent.CountDownLatch(1)
    override fun nativeSetPaused(paused: Boolean) {
        val gate = pauseGate
        if (paused && gate != null) {
            pauseGate = null
            atPauseGate.countDown()
            gate.await()
        }
        synchronized(calls) { record("paused=$paused") }
        this.paused = paused
    }
    override fun nativeReset() = record("reset")
    override fun nativeGetLastError(): String = lastError
    override fun nativeSetVideoMode(videoMode: Int): Int = 0.also { record("video") }
    override fun nativeSetSpeedPercent(percent: Int): Int = percent.also { record("speed"); speedPercent = it }
    override fun nativeSetSpeakerVolume(percent: Int): Int = percent.also { record("speaker") }
    override fun nativeSetMockingboardVolume(percent: Int): Int = percent.also { record("mockingboard") }

    /** Slot 4 in the IIgs battery RAM: 1 Mockingboard, 0 mouse port, -1 no IIgs to ask. */
    var mockingboard = -1
    override fun nativeGetMockingboard(): Int = mockingboard
    override fun nativeSetMockingboard(on: Boolean): Int {
        if (mockingboard < 0) return -1
        mockingboard = if (on) 1 else 0
        record("set mockingboard $on")
        return 0
    }
    override fun nativeSetAudioMuted(muted: Boolean) = record("muted")
    /** What nativeLoadState / nativeSaveState return. */
    var loadStateResult = 0
    var saveStateResult = 0
    override fun nativeLoadState(path: String): Int = loadStateResult.also { record("loadState") }
    /** What nativeSetWriteProtect returns. */
    var writeProtectResult = 0
    override fun nativeSetWriteProtect(drive: Int, on: Boolean): Int = writeProtectResult.also { record("protect $drive $on") }

    // Not part of the machine's life.
    override fun nativeKeyDown(pressToken: Long, appleKey: Int) = Unit
    override fun nativeKeyUp(pressToken: Long) = Unit
    override fun nativeReleaseAllKeys() = Unit
    override fun nativeSetCapsLock(enabled: Boolean) = record("caps=$enabled")
    override fun nativeSetPaddleButtons(buttonMask: Int) = Unit
    override fun nativeSetAppleKeys(keyMask: Int) = Unit
    override fun nativeSetPaddleAxes(x: Float, y: Float) = Unit
    override fun nativeGetMinSpeedPercent(): Int = 50
    override fun nativeGetMaxSpeedPercent(): Int = 390
    override fun nativeCopyFrameToBitmap(bitmap: Bitmap, force: Boolean): Int = 0
    /** What the screen shows: a native screen grab ([width, height, pixels…]) and the text screen's codes. */
    var frame: IntArray? = null
    var textScreen: IntArray? = null
    override fun nativeSnapshotFrame(): IntArray? = frame
    override fun nativeReadTextScreen(): IntArray? = textScreen
    /** Where the fake engine shows the Apple's screen in its picture. */
    override var screenArea: ScreenArea = ScreenArea.WHOLE
    /** What nativeInsertDisk / nativeInsertHardDisk return (0 = in). */
    var insertResult = 0
    override fun nativeInsertDisk(path: String, drive: Int): Int = insertResult.also { record("insert $drive") }
    override fun nativeEjectDisk(drive: Int): Int = 0.also { record("eject $drive") }
    override fun nativeInsertHardDisk(path: String, drive: Int): Int = insertResult.also { record("insert hd") }
    override fun nativeEjectHardDisk(drive: Int): Int = 0.also { record("eject hd") }
    override fun nativeGetDiskActivity(): IntArray? = null
    override fun nativeFlushDisks(): Int = 0.also { record("flush") }
    override fun nativeSaveState(path: String): Int = saveStateResult.also { record("saveState") }
    override fun neutralizeCustomInput() = Unit

    // Clipboard paste: [pasteRemaining] is what nativeGetPasteRemaining returns.
    var pasteAccepted = true
    var pasteRemaining = -1
    var speedPercent: Int? = null
    var pasteCancelled = false
    override fun nativePasteText(keys: ByteArray): Int = if (pasteAccepted) keys.size else -1
    override fun nativeCancelPaste() { pasteCancelled = true }
    override fun nativeGetPasteRemaining(): Int = pasteRemaining
}
