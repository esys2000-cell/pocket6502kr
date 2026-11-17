package com.pocket6502.check

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pocket6502.apple.core.AppleModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One controller going from AppleWin to KEGS and back, as BOOT does when a
 * game needs the other machine: each start must stop the other engine and
 * leave the new one answering keys, drawing frames and reading its screen.
 */
@RunWith(AndroidJUnit4::class)
class EngineSwitchCheck {

    @get:Rule
    val screen = KeepScreenOn()

    private lateinit var machine: CheckMachine

    @Before
    fun setUp() {
        machine = CheckMachine()
        CheckRoms.assume(AppleModel.IIE_ENHANCED)
        CheckRoms.assume(AppleModel.IIGS)
    }

    @After
    fun shutDown() = machine.close()

    @Test
    fun switchesBetweenEnginesBothWays() {
        for ((step, model) in listOf(AppleModel.IIE_ENHANCED, AppleModel.IIGS, AppleModel.IIE_ENHANCED).withIndex()) {
            machine.bootToPrompt(model)
            val answer = (step + 2) * 11
            machine.printAndExpect("${step + 2}*11", "$answer")
            val frame = machine.copyFrame(machine.frameSize())
            assertEquals("${model.label}'s frame after switching", frame.expected, frame.answer)
            assertEquals("${model.label} has a border port", model.hasBorder, machine.capabilities.border != null)
        }
    }
}
