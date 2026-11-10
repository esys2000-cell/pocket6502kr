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
