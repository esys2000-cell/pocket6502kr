package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleSpeeds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineSpeedsTest {
    @Test
    fun theIiAndIieShowMultiples() {
        val labels = AppleSpeeds.II.presets.map(AppleSpeeds.II::label)
        assertEquals(listOf("0.5X", "1X", "2X", "3X"), labels)
    }

    @Test
    fun theIigsShowsItsRealSpeeds() {
        val labels = AppleSpeeds.IIGS.presets.map(AppleSpeeds.IIGS::label)
        assertEquals(listOf("1 MHz", "2.8 MHz", "8 MHz"), labels)
    }

    @Test
    fun everyMachineHasNormalSpeedAndItsOwnSetting() {
        for (speeds in AppleSpeeds.ALL) {
            assertTrue("$speeds offers normal speed", MachineSpeeds.STOCK_PERCENT in speeds.presets)
            assertEquals("$speeds slowest first", speeds.presets.sorted(), speeds.presets)
        }
        assertEquals(
            "one setting each",
            AppleSpeeds.ALL.size,
            AppleSpeeds.ALL.map { it.settingKey }.toSet().size
        )
        assertEquals("the II/IIe keep the setting from before the IIgs", "speed_percent", AppleSpeeds.II.settingKey)
    }

    @Test
    fun aStoredSpeedTheMachineDoesNotOfferIsNormal() {
        assertEquals(200, AppleSpeeds.II.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, AppleSpeeds.IIGS.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, AppleSpeeds.II.validOrStock(286))
    }

    @Test
    fun eachModelHasItsMachinesSpeeds() {
        assertSame(AppleSpeeds.IIGS, AppleModel.IIGS.speeds)
        for (model in AppleModel.entries - AppleModel.IIGS) assertSame(AppleSpeeds.II, model.speeds)
    }
}
