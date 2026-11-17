package com.rainbowdev.pocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelCatalogTest {

    private val orb = OrbModel.CATALOG

    @Test
    fun aStoredIdNamesItsModel() {
        assertEquals(OrbModel.GRAND, orb.byStoredId(OrbModel.GRAND.storedId))
        assertNull(orb.byStoredId(99))
    }

    @Test
    fun nothingKeptOrAnUnknownIdGivesTheDefault() {
        assertEquals(OrbModel.DEFAULT, orb.byStoredIdOrDefault(null))
        assertEquals(OrbModel.DEFAULT, orb.byStoredIdOrDefault(99))
        assertEquals(OrbModel.MARK_I, orb.byStoredIdOrDefault(OrbModel.MARK_I.storedId))
    }

    @Test
    fun theModelsAreInMenuOrderWithTheirKeyboards() {
        assertEquals(OrbModel.entries, orb.all)
        assertEquals(OrbModel.entries.map { it.keyboard }.distinct(), orb.keyboards.all)
    }

    @Test
    fun theDefaultMustBeOneOfTheModels() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(OrbModel.MARK_I), OrbModel.GRAND, OrbModel.CATALOG.keyboards.profileFormat, OrbVideoMode.SHARP)
        }
    }

    @Test
    fun twoModelsCantShareAStoredId() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(OrbModel.MARK_I, OrbModel.MARK_I), OrbModel.MARK_I, OrbModel.CATALOG.keyboards.profileFormat, OrbVideoMode.SHARP)
        }
    }

    @Test
    fun aModelsBootOrderListsEachOfItsBootingDrivesOnce() = with(OrbSlots) {
        fun startingFrom(vararg order: MediaSlot) = object : MachineModel by OrbModel.MARK_I {
            override val bootOrder = order.toList()
        }
        val wrong = listOf(
            startingFrom(HD, D1, TAPE),                  // the cartridge left out
            startingFrom(CARTRIDGE, HD, D1, D1, TAPE),   // D1 twice
            startingFrom(CARTRIDGE, HD, D1, D2, TAPE)    // D2 doesn't boot
        )
        for (model in wrong) {
            assertThrows(IllegalArgumentException::class.java) {
                ModelCatalog(listOf(model), model, profileFormat, OrbVideoMode.SHARP)
            }
        }
        val reordered = startingFrom(D1, TAPE, CARTRIDGE, HD)
        assertEquals(listOf(reordered), ModelCatalog(listOf(reordered), reordered, profileFormat, OrbVideoMode.SHARP).all)
    }

    @Test
    fun aKeyboardsProfilesPlaceControlsForExactlyTheInputsItsModelsDevicesTake() {
        val grandWithoutOne = object : MachineModel by OrbModel.GRAND {
            override val mouse: MouseHardware? = null
        }
        val markWithOne = object : MachineModel by OrbModel.MARK_I {
            override val mouse: MouseHardware = MouseHardware.BuiltIn
        }
        val grandWithDials = object : MachineModel by OrbModel.GRAND {
            override val mouse: MouseHardware = MouseHardware.InControlPort
            override val controlPorts: ControlPortHardware = KitModel.PORTS
        }
        assertEquals("the Kit's keyboard has the mouse's and the dial's", setOf(PortInput.Mouse, PortInput.Dial), KitModel.ONE.deviceInputs)
        for (model in listOf(grandWithoutOne, markWithOne, grandWithDials)) {
            assertThrows(IllegalArgumentException::class.java) {
                ModelCatalog(listOf(model), model, profileFormat, model.videoModes.firstOrNull())
            }
        }
    }

    @Test
    fun aMouseIsInAControlPortExactlyWhenADeviceForItTakesTheMouse() {
        val grandTakingOne = object : MachineModel by OrbModel.GRAND {
            override val mouse: MouseHardware = MouseHardware.InControlPort
            override val controlPorts: ControlPortHardware = KitModel.PORTS
            override val keyboard: KeyboardLayout = KitModel.ONE.keyboard
        }
        val withNoneThatTakesIt = object : MachineModel by grandTakingOne {
            override val controlPorts: ControlPortHardware = OrbModel.GRAND_PORTS
        }
        val builtInBesideOne = object : MachineModel by grandTakingOne {
            override val mouse: MouseHardware = MouseHardware.BuiltIn
        }
        assertEquals(listOf(grandTakingOne), ModelCatalog(listOf(grandTakingOne), grandTakingOne, profileFormat, null).all)
        for (model in listOf(withNoneThatTakesIt, builtInBesideOne)) {
            assertThrows(IllegalArgumentException::class.java) {
                ModelCatalog(listOf(model), model, profileFormat, null)
            }
        }
    }

    @Test
    fun theDefaultVideoModeIsOneOfTheModelsModes() {
        assertEquals(OrbVideoMode.SHARP, orb.defaultVideoMode)
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(OrbModel.entries, OrbModel.DEFAULT, profileFormat, KitVideoMode.LCD)
        }
    }

    @Test
    fun modelsWithVideoModesNameTheirDefault() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(OrbModel.entries, OrbModel.DEFAULT, profileFormat, defaultVideoMode = null)
        }
    }

    @Test
    fun modelsWithNoVideoModesNameNone() {
        assertNull(ModelCatalog(listOf(OrbModel.GRAND), OrbModel.GRAND, profileFormat, null).defaultVideoMode)
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(OrbModel.GRAND), OrbModel.GRAND, profileFormat, OrbVideoMode.SHARP)
        }
    }

    private val profileFormat = OrbModel.CATALOG.keyboards.profileFormat
}
