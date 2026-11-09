package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MachineSpeedsTest {
    @Test
    fun aSpeedIsShownAsTheFamilySays() {
        assertEquals(listOf("0.5X", "1X", "2X", "3X"), OrbSpeeds.MARK.presets.map(OrbSpeeds.MARK::label))
    }

    @Test
    fun aStoredSpeedTheMachineDoesNotOfferIsNormal() {
        assertEquals(200, OrbSpeeds.MARK.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, OrbSpeeds.GRAND.validOrStock(200))
        assertEquals(MachineSpeeds.STOCK_PERCENT, OrbSpeeds.MARK.validOrStock(286))
    }
}
