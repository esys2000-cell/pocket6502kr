package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelCatalogTest {

    private val apple = AppleModel.CATALOG

    @Test
    fun aStoredIdNamesItsModel() {
        assertEquals(AppleModel.IIGS, apple.byStoredId(AppleModel.IIGS.storedId))
        assertNull(apple.byStoredId(99))
    }

    @Test
    fun nothingKeptOrAnUnknownIdGivesTheDefault() {
        assertEquals(AppleModel.DEFAULT, apple.byStoredIdOrDefault(null))
        assertEquals(AppleModel.DEFAULT, apple.byStoredIdOrDefault(99))
        assertEquals(AppleModel.II, apple.byStoredIdOrDefault(AppleModel.II.storedId))
    }

    @Test
    fun theModelsAreInMenuOrderWithTheirKeyboards() {
        assertEquals(AppleModel.entries, apple.all)
        assertEquals(AppleModel.entries.map { it.keyboard }.distinct(), apple.keyboards.all)
    }

    @Test
    fun theDefaultMustBeOneOfTheModels() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(AppleModel.II), AppleModel.IIGS)
        }
    }

    @Test
    fun twoModelsCantShareAStoredId() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelCatalog(listOf(AppleModel.II, AppleModel.II), AppleModel.II)
        }
    }
}
