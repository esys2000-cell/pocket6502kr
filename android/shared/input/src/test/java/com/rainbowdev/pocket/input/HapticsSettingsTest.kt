package com.rainbowdev.pocket.input

import com.rainbowdev.pocket.core.ScreenPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticsSettingsTest {
    private val store = object : HapticsStore {
        override var enabled = false
        override var strengthPercent = 60
        override var lengthMs = 20
    }
    private val buzzer = object : Buzzer {
        override val available = true
        override val strengthAdjustable = false
        val buzzes = mutableListOf<Pair<Int, Int>>()
        override fun buzz(strengthPercent: Int, lengthMs: Int) { buzzes += strengthPercent to lengthMs }
    }
    private val hapticsUi = ScreenPart.of(HapticsSettings.shown(store, buzzer))
    private val haptics = HapticsSettings(hapticsUi, store, buzzer)

    @Test
    fun startsWithTheKeptSettingsAndWhatTheMotorCanDo() {
        assertEquals(HapticsUi(false, 60, 20, available = true, strengthAdjustable = false), hapticsUi.current)
    }

    @Test
    fun keyPressesBuzzOnlyWhenHapticsAreOn() {
        haptics.keyPressed()
        assertTrue(buzzer.buzzes.isEmpty())
        haptics.setEnabled(true)
        assertEquals("switching on buzzes once to show it", listOf(60 to 20), buzzer.buzzes)
        haptics.keyPressed()
        assertEquals(2, buzzer.buzzes.size)
        assertTrue(store.enabled)
    }

    @Test
    fun aDialTicksAtHalfStrengthAndBumpsItsEndsAtFullStrengthForTwiceAsLong() {
        haptics.dialTick()
        haptics.dialStop()
        assertTrue("off: nothing", buzzer.buzzes.isEmpty())
        haptics.setEnabled(true)
        buzzer.buzzes.clear()
        haptics.dialTick()
        haptics.dialStop()
        assertEquals(listOf(30 to 20, 60 to 40), buzzer.buzzes)
    }

    @Test
    fun aDialsEndBumpIsNoLongerThanTheLongestBuzz() {
        haptics.setEnabled(true)
        haptics.setLength(30)
        buzzer.buzzes.clear()
        haptics.dialStop()
        assertEquals(listOf(60 to TouchHaptics.MAX_LENGTH_MS), buzzer.buzzes)
    }

    @Test
    fun strengthAndLengthAreKeptWithinTheirRange() {
        haptics.setStrength(150)
        haptics.setLength(1)
        assertEquals(100, hapticsUi.current.strengthPercent)
        assertEquals(TouchHaptics.MIN_LENGTH_MS, hapticsUi.current.lengthMs)
        assertEquals(100, store.strengthPercent)
        assertEquals(TouchHaptics.MIN_LENGTH_MS, store.lengthMs)
        haptics.test()
        assertEquals(listOf(100 to TouchHaptics.MIN_LENGTH_MS), buzzer.buzzes)
        assertFalse(hapticsUi.current.enabled)
    }
}
