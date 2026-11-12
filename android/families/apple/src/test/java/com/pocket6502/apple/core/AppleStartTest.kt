package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.FakeEngine
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.media.FakeDrives
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** START A PROGRAM's start: built by the screens, made ready by its step, read typed by the Apple engine. */
class AppleStartTest {
    private val target = AutoStart.Target("HELLO", 'A', "Hello")
    private val drives = FakeDrives()
    private val step = AppleProgramStartStep(drives, Dispatchers.Unconfined)

    @Test
    fun anAppleStartComesBackTypedAndAnyOtherIsAMistake() {
        val requested = AppleStart.Requested(target)
        assertSame(requested, AppleStart.of(requested))
        assertNull(AppleStart.of(null))
        assertThrows(IllegalArgumentException::class.java) {
            AppleStart.of(object : FamilyStart { override val title = "a C64 start" })
        }
    }

    @Test
    fun theStepIsForAppleWinsModels() {
        assertTrue(step.appliesTo(AppleModel.IIE_ENHANCED))
        assertTrue(step.appliesTo(AppleModel.II))
        assertFalse(step.appliesTo(AppleModel.IIGS))
    }

    @Test
    fun theStepMakesARequestReadyAndLeavesTheRest() = runBlocking {
        val ready = step.beforeStart(AppleModel.IIE_ENHANCED, AppleStart.Requested(target)).familyStart as AppleStart.Ready
        assertEquals(target, ready.target)
        // A BASIC program starts by DOS: nothing read to start without it.
        assertNull(ready.withoutDos)
        assertSame(ready, step.beforeStart(AppleModel.IIE_ENHANCED, ready).familyStart)
        assertNull(step.beforeStart(AppleModel.IIE_ENHANCED, null).familyStart)
    }

    @Test
    fun theEngineGetsTheReadyStartAndRefusesARequest() {
        var got: AppleStart.Ready? = null
        val engine = object : AppleEngine, Engine by FakeEngine() {
            override fun start(start: EngineStart, program: AppleStart.Ready?): EngineStartResult {
                got = program
                return EngineStartResult.Started
            }
            override fun start(start: EngineStart): EngineStartResult = super<AppleEngine>.start(start)
        }
        val ready = AppleStart.Ready(target, withoutDos = null)
        engine.start(engineStart(familyStart = ready))
        assertSame(ready, got)
        assertThrows(IllegalStateException::class.java) { engine.start(engineStart(familyStart = AppleStart.Requested(target))) }
    }
}
