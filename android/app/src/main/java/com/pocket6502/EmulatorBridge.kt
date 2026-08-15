package com.pocket6502

object EmulatorBridge {
    init {
        System.loadLibrary("pocket6502")
    }

    external fun nativeInit(
        diskPath: String?,
        disk2Path: String? = null,
        hdPath: String? = null,
        appleModel: Int = 3,
        romDirectoryPath: String? = null
    ): Int
    external fun nativeKeyDown(pressToken: Long, appleKey: Int)
    external fun nativeKeyUp(pressToken: Long)
    external fun nativeReleaseAllKeys()
    external fun nativeSetCapsLock(enabled: Boolean)
    external fun nativeSetPaddleButton(button: Int, pressed: Boolean)
    external fun nativeSetPaddleButtons(buttonMask: Int)
    external fun nativeSetPaddleAxes(x: Float, y: Float)
    external fun nativeRun()
    external fun nativeStop()
    external fun nativeSetPaused(paused: Boolean)
    external fun nativeReset()
    external fun nativeGetApple2Model(): Int
    external fun nativeSetSpeedPercent(percent: Int): Int
    external fun nativeGetSpeedPercent(): Int
    external fun nativeSetAudioMuted(muted: Boolean)
    external fun nativeGetAudioMuted(): Boolean
    external fun nativeSetSpeakerVolume(percent: Int): Int
    external fun nativeGetSpeakerVolume(): Int
    external fun nativeSetMockingboardVolume(percent: Int): Int
    external fun nativeGetMockingboardVolume(): Int
    external fun nativeSetVideoMode(videoMode: Int): Int
    external fun nativeGetVideoMode(): Int
    external fun nativeGetFrameBuffer(): IntArray?
    external fun nativeGetWidth(): Int
    external fun nativeGetHeight(): Int
    external fun nativeInsertDisk(path: String, drive: Int = 1): Int
    external fun nativeEjectDisk(drive: Int = 1): Int
    external fun nativeInsertHardDisk(path: String, drive: Int = 1): Int
    external fun nativeEjectHardDisk(drive: Int = 1): Int
    external fun nativeGetLastError(): String
    external fun nativeGetDebugInfo(): String
    /**
     * Live query: [d1Status, d2Status, activeDrive, track].
     * Status values match AppleWin Disk_Status_e (OFF/READ/WRITE/PROT/EMPTY/SPIN).
     */
    external fun nativeGetDiskActivity(): IntArray?

    external fun nativeSaveState(path: String): Int
    external fun nativeLoadState(path: String): Int

    fun neutralizeCustomInput() {
        nativeReleaseAllKeys()
        nativeSetPaddleAxes(0f, 0f)
        nativeSetPaddleButtons(0)
    }
}
