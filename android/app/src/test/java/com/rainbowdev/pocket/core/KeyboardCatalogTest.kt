package com.rainbowdev.pocket.core

import com.pocket6502.core.AppleModel
import com.pocket6502.input.AppleKeyboardFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class KeyboardCatalogTest {
    private val apple = AppleModel.CATALOG.keyboards

    @Test
    fun theTabsAreTheModelsKeyboardsInModelOrder() {
        assertEquals(
            listOf(AppleKeyboardFamily.APPLE_II, AppleKeyboardFamily.APPLE_IIE, AppleKeyboardFamily.APPLE_IIGS),
            apple.all
        )
    }

    @Test
    fun aStoredIdNamesItsKeyboard() {
        AppleKeyboardFamily.entries.forEach { assertSame(it, apple.byId(it.name)) }
        assertNull(apple.byId("APPLE_IIC"))
    }

    @Test
    fun aKeyboardWorksWithTheModelsThatHaveIt() {
        assertEquals("Works with II and II Plus", apple.worksWith(AppleKeyboardFamily.APPLE_II))
        assertEquals("Works with IIe Original and IIe Enhanced", apple.worksWith(AppleKeyboardFamily.APPLE_IIE))
        assertEquals("Works with IIgs", apple.worksWith(AppleKeyboardFamily.APPLE_IIGS))
    }

    @Test
    fun moreThanTwoModelsAreListedWithCommas() {
        val threeOnOneKeyboard = KeyboardCatalog(listOf(AppleModel.II, AppleModel.II_PLUS, AppleModel.II))
        assertEquals("Works with II, II Plus and II", threeOnOneKeyboard.worksWith(AppleKeyboardFamily.APPLE_II))
    }
}
