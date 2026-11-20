package com.rainbowdev.pocket.roms

import com.rainbowdev.pocket.core.FakeBootRoms
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Test

/** Core's ROM fake says of the Orb what [OrbRoms] says, so the tests below roms boot as a real catalog would. */
class FakeBootRomsTest {
    private val fake = FakeBootRoms()

    @Test
    fun eachModelNeedsTheFirmwareTheCatalogGivesIt() {
        for (model in OrbModel.entries) for (slot in OrbSlots.ALL) {
            assertEquals("$model ${slot.label}", slot.id in OrbRoms.catalog.firmwareSlots(model), fake.needsFirmware(model, slot.id))
        }
    }

    @Test
    fun eachModelChoosesAmongTheCatalogsRomsInItsOrder() {
        for (model in OrbModel.entries) assertEquals("$model", OrbRoms.catalog.choicesFor(model), fake.choicesFor(model))
    }

    @Test
    fun aChosenRomIsMissingAsItsCatalogFile() {
        for (rom in OrbRom.entries) assertEquals(OrbRoms.catalog.filesOf(rom, OrbModel.GRAND).single(), rom.file)
    }
}
