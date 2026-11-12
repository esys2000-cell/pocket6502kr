package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.SaveStateResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** The save-state codes jni_disks.cpp and jni_kegs.c return. */
class NativeSaveStateTest {
    private fun result(code: Int) = NativeSaveState.result(code) { "why" }

    @Test
    fun eachCodeIsItsResultAndAFailureCarriesTheEnginesReason() {
        assertEquals(SaveStateResult.Done, result(0))
        assertEquals(SaveStateResult.NotRunning, result(-1))
        assertEquals(SaveStateResult.NoFile, result(-2))
        assertEquals(SaveStateResult.Refused("why"), result(-3))
        assertEquals(SaveStateResult.NotWritten("why"), result(-4))
    }

    @Test
    fun anUnknownCodeIsARefusal() {
        assertEquals(SaveStateResult.Refused("why"), result(-9))
    }
}
