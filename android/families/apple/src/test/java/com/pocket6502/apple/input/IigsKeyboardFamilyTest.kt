package com.pocket6502.apple.input

import android.view.KeyEvent
import com.pocket6502.apple.core.AppleModel
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.core.KeyboardCatalog
import com.rainbowdev.pocket.core.LetterLayout
import com.rainbowdev.pocket.core.StripLayer
import com.rainbowdev.pocket.input.split.splitLabel
import com.rainbowdev.pocket.core.PortInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The IIgs has its own keyboard family. For now it has the IIe's keys, so
 * its keyboards, SPLIT, the physical keyboard and the controller default
 * behave as the IIe's; only the names differ (Solid Apple is OPTION).
 */
class IigsKeyboardFamilyTest {
    private val iie = AppleKeyboardFamily.APPLE_IIE
    private val iigs = AppleKeyboardFamily.APPLE_IIGS

    @Test
    fun theIIgsHasItsOwnFamily() {
        assertEquals(iigs, AppleModel.IIGS.keyboardFamily)
        assertEquals(iie, AppleModel.IIE_ENHANCED.keyboardFamily)
    }

    @Test
    fun theIIgsHasEveryKeyOfTheIIe() {
        assertEquals(
            iie.keys.paletteKeys.map { it.action },
            iigs.keys.paletteKeys.map { it.action }
        )
        assertTrue(iigs.hasLowerCase)
    }

    @Test
    fun solidAppleIsCalledOptionOnTheIIgs() {
        assertEquals("OPTION", iigs.keys.paletteKeys.single { it.action == "SOLID_APPLE" }.text)
        assertEquals("SA", iie.keys.paletteKeys.single { it.action == "SOLID_APPLE" }.text)
        assertEquals("OPTION", splitLabel("SOLID_APPLE", iigs))
        assertEquals("SA", splitLabel("SOLID_APPLE", iie))
        assertEquals("OPTION", iigs.keys.name("SOLID_APPLE"))
        assertEquals("OA", iigs.keys.name("OPEN_APPLE"))
        assertEquals("OPTION", iigs.keys.rows.flatten().single { it.action == "SOLID_APPLE" }.label)
    }

    @Test
    fun onlyTheIIgsHasAMouseAndARESETHint() {
        assertEquals(listOf(iigs), AppleKeyboardFamily.entries.filter { PortInput.Mouse in it.deviceControls.inputs })
        assertTrue("every Apple's game port takes the DIAL", AppleKeyboardFamily.entries.all { PortInput.Dial in it.deviceControls.inputs })
        assertEquals("RESET", iigs.hintedKey)
        assertEquals(null, iie.hintedKey)
    }

    @Test
    fun splitAndTheControllerDefaultAreTheIIes() {
        for (letters in LetterLayout.entries) for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            assertEquals("$letters $layer $left", iie.keys.split(layer, left, letters), iigs.keys.split(layer, left, letters))
        }
        assertEquals(ControllerMap.default(iie), ControllerMap.default(iigs))
    }

    @Test
    fun aPhysicalKeyboardTypesAsOnTheIIe() {
        val keys = listOf(
            KeyEvent.KEYCODE_DPAD_UP to 0, KeyEvent.KEYCODE_FORWARD_DEL to 0,
            KeyEvent.KEYCODE_ALT_LEFT to 0, KeyEvent.KEYCODE_ALT_RIGHT to 0,
            KeyEvent.KEYCODE_A to 'a'.code
        )
        for ((key, typed) in keys) for (caps in listOf(true, false)) {
            assertEquals(
                "$key caps $caps",
                ApplePhysicalKeys.map(key, typed, false, iie, caps),
                ApplePhysicalKeys.map(key, typed, false, iigs, caps)
            )
        }
    }

    @Test
    fun aFamilyIsATabWhereOneOfItsModelsIsOffered() {
        assertEquals(
            listOf(AppleKeyboardFamily.APPLE_II, iie),
            KeyboardCatalog(AppleModel.entries - AppleModel.IIGS, AppleModel.CATALOG.keyboards.profileFormat).all
        )
        assertEquals(
            listOf(AppleKeyboardFamily.APPLE_II, iie, iigs),
            KeyboardCatalog(AppleModel.entries.toList(), AppleModel.CATALOG.keyboards.profileFormat).all
        )
        assertFalse(iigs in KeyboardCatalog(listOf(AppleModel.II), AppleModel.CATALOG.keyboards.profileFormat).all)
    }
}
