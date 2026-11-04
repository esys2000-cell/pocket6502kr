package com.pocket6502.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineSpeedsTest {
    @Test
    fun theIiAndIieShowMultiples() {
        val labels = MachineSpeeds.APPLE_II.presets.map(MachineSpeeds.APPLE_II::label)
        assertEquals(listOf("0.5X", "1X", "2X", "3X"), labels)
    }

    @Test
    fun theIigsShowsItsRealSpeeds() {
        val labels = MachineSpeeds.APPLE_IIGS.presets.map(MachineSpeeds.APPLE_IIGS::label)
        assertEquals(listOf("1 MHz", "2.8 MHz", "8 MHz"), labels)
    }

    @Test
    fun everyMachineHasNormalSpeedAndItsOwnSetting() {
        for (speeds in MachineSpeeds.entries) {
            assertTrue("$speeds offers normal speed", MachineSpeeds.STOCK_PERCENT in speeds.presets)
            assertEquals("$speeds slowest first", speeds.presets.sorted(), speeds.presets)
        }
        assertEquals(
            "one setting each",
            MachineSpeeds.entries.size,
            MachineSpeeds.entries.map { it.settingKey }.toSet().size
        )
        assertEquals("the II/IIe keep the setting from before the IIgs", "speed_percent", MachineSpeeds.APPLE_II.settingKey)
    }

    @Test
    fun aStoredSpeedTheMachineDoesNotOfferIsNormal() {
        assertEquals(200, MachineSpeeds.APPLE_II.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, MachineSpeeds.APPLE_IIGS.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, MachineSpeeds.APPLE_II.validOrStock(286))
    }

    @Test
    fun eachModelHasItsMachinesSpeeds() {
        assertSame(MachineSpeeds.APPLE_IIGS, AppleModel.IIGS.speeds)
        for (model in AppleModel.entries - AppleModel.IIGS) assertSame(MachineSpeeds.APPLE_II, model.speeds)
    }
}
