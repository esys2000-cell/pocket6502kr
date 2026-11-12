package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.SaveStateResult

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
