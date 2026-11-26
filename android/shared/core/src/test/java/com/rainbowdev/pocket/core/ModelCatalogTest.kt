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

    /** A card's pick is any model of its family (the card checked its drives); AUTO picks among [LastModels.auto]'s groups. */
    @Test
    fun aGamesCardPickOfItsFamilyWins() {
        assertEquals(OrbModel.entries.filter { it.group == OrbModel.MARK_GROUP }, orb.modelsOf(OrbModel.MARK_GROUP))
        assertEquals(listOf<MachineModel>(OrbModel.GRAND), orb.modelsOf(OrbModel.GRAND_GROUP))
        val last = LastModels.of(orb, kept = { null }, current = OrbModel.DEFAULT.storedId)
        assertEquals("AUTO: the family's last used", OrbModel.DEFAULT, last.forGame(marks, own = GameChoice.Default))
        assertEquals(OrbModel.MARK_III, last.forGame(marks, own = GameChoice.Own(OrbModel.MARK_III)))
        assertEquals("the Grand: AUTO wouldn't pick it, but the card did", OrbModel.GRAND, last.forGame(marks, own = GameChoice.Own(OrbModel.GRAND)))
        assertEquals("another family's model isn't the game's", OrbModel.DEFAULT, last.forGame(marks, own = GameChoice.Own(KitModel.ONE)))
    }

    /** The family remembers one model, the Grand included, as the Apple II's does its IIgs. */
    @Test
    fun theFamilysLastUsedIsAnyOfItsModelsAndStartsTheGamesItsDrivesTake() {
        val grandLast = LastModels.of(orb, kept = { OrbModel.GRAND.storedId }, current = null)
        assertEquals("the Grand is the family's", OrbModel.GRAND, grandLast.forFamily(OrbModel.FAMILY))
        assertEquals("a game both take starts on the Grand", OrbModel.GRAND, grandLast.forGame(both, GameChoice.Default))
        assertEquals("one only the Marks take starts on the Marks' default", orb.defaultOf(OrbModel.MARK_GROUP),
            grandLast.forGame(marks, GameChoice.Default))
    }

    @Test
    fun aGamesCatalogModelStartsItUnlessItsOwnIsChosen() {
        val last = LastModels.of(orb, kept = { null }, current = OrbModel.DEFAULT.storedId)
        val catalog = orb.catalogModel(OrbModel.MARK_III.catalogName, last.forFamily(OrbModel.FAMILY))
        assertEquals("a catalog name is its model's", OrbModel.MARK_III, catalog)
        assertEquals("the catalog's over the family's", OrbModel.MARK_III, last.forGame(marks, GameChoice.Default, catalog))
        assertEquals("the player's own over the catalog's", OrbModel.MARK_I,
            last.forGame(marks, GameChoice.Own(OrbModel.MARK_I), catalog))
        assertEquals("one whose drives don't take its disks isn't the game's", OrbModel.DEFAULT,
            last.forGame(marks, GameChoice.Default, OrbModel.GRAND))
        assertEquals("a name no model has", null, orb.catalogModel("Mark IX", OrbModel.DEFAULT))
    }

    /** The catalog names a model of the game's family, whichever model the family last used. */
    @Test
    fun aCatalogModelIsFoundFromAnyModelOfTheFamily() {
        assertEquals(OrbModel.MARK_III, orb.catalogModel(OrbModel.MARK_III.catalogName, OrbModel.GRAND))
    }

    private val marks = listOf(OrbModel.MARK_GROUP)
    private val both = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)

    /** The app's catalog keeps each family's own default, not only the first family's (the Atari's 130XE, not its first model). */
    @Test
    fun aCombinedCatalogKeepsEachFamilysOwnDefault() {
        val orbsDefaultNotFirst = ModelCatalog(listOf(OrbModel.MARK_I, OrbModel.MARK_III, OrbModel.GRAND), OrbModel.MARK_III,
            OrbModel.CATALOG.keyboards.profileFormat)
        val app = ModelCatalog.combined(listOf(KitModel.CATALOG, orbsDefaultNotFirst), KitModel.CATALOG.keyboards.profileFormat)
        assertEquals("the first family's is the app's", KitModel.ONE, app.default)
        assertEquals("the Orbs' own, though not their first", OrbModel.MARK_III, app.defaultOf(OrbModel.FAMILY))
        assertEquals(OrbModel.MARK_III, app.defaultOf(OrbModel.MARK_GROUP))
        assertEquals("a group without it: its first", OrbModel.GRAND, app.defaultOf(OrbModel.GRAND_GROUP))
        assertEquals("AUTO falls back to it", OrbModel.MARK_III,
            LastModels.of(app, kept = { null }, current = KitModel.ONE.storedId).forFamily(OrbModel.FAMILY))
    }

    @Test
    fun theDefaultMustBeOneOfTheModels() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(OrbModel.MARK_I), OrbModel.GRAND, OrbModel.CATALOG.keyboards.profileFormat)
        }
    }

    @Test
    fun twoModelsCantShareAStoredId() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(OrbModel.MARK_I, OrbModel.MARK_I), OrbModel.MARK_I, OrbModel.CATALOG.keyboards.profileFormat)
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
                ModelCatalog(listOf(model), model, profileFormat)
            }
        }
        val reordered = startingFrom(D1, TAPE, CARTRIDGE, HD)
        assertEquals(listOf(reordered), ModelCatalog(listOf(reordered), reordered, profileFormat).all)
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
                ModelCatalog(listOf(model), model, profileFormat)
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
        assertEquals(listOf(grandTakingOne), ModelCatalog(listOf(grandTakingOne), grandTakingOne, profileFormat).all)
        for (model in listOf(withNoneThatTakesIt, builtInBesideOne)) {
            assertThrows(IllegalArgumentException::class.java) {
                ModelCatalog(listOf(model), model, profileFormat)
            }
        }
    }

    private val profileFormat = OrbModel.CATALOG.keyboards.profileFormat
}
