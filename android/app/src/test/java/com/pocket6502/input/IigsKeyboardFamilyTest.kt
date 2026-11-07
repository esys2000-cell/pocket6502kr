package com.pocket6502.input

import com.pocket6502.core.AppleModel
import com.pocket6502.core.keyboardFamiliesOf
import com.pocket6502.custominput.ControllerMap
import com.pocket6502.split.splitKeys
import com.pocket6502.split.splitLabel
import com.pocket6502.input.strips.StripLayer
import android.view.KeyEvent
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
            AppleKeyboards.keys(iie).map { it.action },
            AppleKeyboards.keys(iigs).map { it.action }
        )
        assertTrue(iigs.hasLowerCase)
    }

    @Test
    fun solidAppleIsCalledOptionOnTheIIgs() {
        assertEquals("OPTION", AppleKeyboards.keys(iigs).single { it.action == "SOLID_APPLE" }.text)
        assertEquals("SA", AppleKeyboards.keys(iie).single { it.action == "SOLID_APPLE" }.text)
        assertEquals("OPTION", splitLabel("SOLID_APPLE", iigs))
        assertEquals("SA", splitLabel("SOLID_APPLE", iie))
    }

    @Test
    fun splitAndTheControllerDefaultAreTheIIes() {
        for (layer in StripLayer.entries) for (left in listOf(true, false)) {
            assertEquals("$layer $left", splitKeys(layer, left, iie), splitKeys(layer, left, iigs))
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
            keyboardFamiliesOf(AppleModel.entries - AppleModel.IIGS)
        )
        assertEquals(
            listOf(AppleKeyboardFamily.APPLE_II, iie, iigs),
            keyboardFamiliesOf(AppleModel.entries.toList())
        )
        assertFalse(iigs in keyboardFamiliesOf(listOf(AppleModel.II)))
    }
}
