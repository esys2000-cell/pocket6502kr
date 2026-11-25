package com.pocket6502.core.settings

import com.rainbowdev.pocket.core.settings.FakeSettingsStores
import com.rainbowdev.pocket.core.settings.SettingsMigrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each released step: converts, keeps new values, harmless when empty, safe twice. */
class SettingsMigrationStepsTest {
    private val stores = FakeSettingsStores()
    private val input get() = stores.file("input_system")

    private fun runStep(version: Int) =
        SettingsMigrationSteps.ALL.first { it.version == version }.run(stores)

    // --- Step 1: Full keyboard opacity index → percent ---

    @Test
    fun step1ConvertsEachOldChoice() {
        for ((index, percent) in listOf(0 to 50, 1 to 70, 2 to 90)) {
            input.values.clear()
            input.putInt("full_keyboard_opacity_index", index)

            runStep(1)

            assertEquals(percent, input.getInt("full_keyboard_opacity_percent", -1))
            assertFalse(input.contains("full_keyboard_opacity_index"))
        }
    }

    @Test
    fun step1TurnsAnUnknownIndexIntoTheOldDefault() {
        input.putInt("full_keyboard_opacity_index", 9)

        runStep(1)

        assertEquals(90, input.getInt("full_keyboard_opacity_percent", -1))
    }

    @Test
    fun step1KeepsAPercentAlreadySet() {
        input.putInt("full_keyboard_opacity_index", 0)
        input.putInt("full_keyboard_opacity_percent", 35)

        runStep(1)

        assertEquals(35, input.getInt("full_keyboard_opacity_percent", -1))
        assertFalse(input.contains("full_keyboard_opacity_index"))
    }

    @Test
    fun step1DoesNothingOnEmptySettings() {
        runStep(1)

        assertTrue(input.values.isEmpty())
    }

    @Test
    fun step1IsSafeToRunTwice() {
        input.putInt("full_keyboard_opacity_index", 1)

        runStep(1)
        runStep(1)

        assertEquals(mapOf<String, Any>("full_keyboard_opacity_percent" to 70), input.values)
    }

    // --- Step 2: Input mode CUSTOM → TOUCHSCREEN ---

    @Test
    fun step2RenamesCustomInBothKeys() {
        input.putString("input_mode", "CUSTOM")
        input.putString("full_return_mode", "CUSTOM")

        runStep(2)

        assertEquals("TOUCHSCREEN", input.getString("input_mode"))
        assertEquals("TOUCHSCREEN", input.getString("full_return_mode"))
    }

    @Test
    fun step2LeavesOtherModesAlone() {
        for (mode in listOf("FULL_KEYBOARD", "VIEWPORT_KEYBOARD", "SPLIT", "CONTROLLER", "TOUCHSCREEN")) {
            input.values.clear()
            input.putString("input_mode", mode)
            input.putString("full_return_mode", mode)

            runStep(2)

            assertEquals(mapOf<String, Any>("input_mode" to mode, "full_return_mode" to mode), input.values)
        }
    }

    @Test
    fun step2DoesNothingOnEmptySettings() {
        runStep(2)

        assertTrue(input.values.isEmpty())
    }

    @Test
    fun step2IsSafeTwice() {
        input.putString("input_mode", "CUSTOM")

        runStep(2)
        runStep(2)

        assertEquals(mapOf<String, Any>("input_mode" to "TOUCHSCREEN"), input.values)
    }

    // --- Step 3: SPLIT's keyboard cameras retired ---

    private fun putCamera(strip: String) {
        input.putFloat("${strip}_scale", 1.4f)
        input.putFloat("${strip}_horizontal_fraction", 0.3f)
        input.putFloat("${strip}_vertical_position", 0.5f)
        input.putBoolean("${strip}_locked", false)
    }

    @Test
    fun step3RemovesEveryStripsCamera() {
        for (strip in listOf("left", "right", "apple2plus_left", "apple2plus_right")) putCamera(strip)
        input.putString("input_mode", "SPLIT")
        input.putFloat("game_viewport_scale", 1.2f)

        runStep(3)

        assertEquals(mapOf<String, Any>("input_mode" to "SPLIT", "game_viewport_scale" to 1.2f), input.values)
    }

    @Test
    fun step3DoesNothingOnEmptySettings() {
        runStep(3)

        assertTrue(input.values.isEmpty())
    }

    @Test
    fun step3IsSafeTwice() {
        putCamera("left")

        runStep(3)
        runStep(3)

        assertTrue(input.values.isEmpty())
    }

    // --- Step 4: SPLIT's keyboard layout choice retired ---

    @Test
    fun step4RemovesBothFamiliesLayoutChoice() {
        input.putString("viewport_keyboard_layout_id_apple_iie", "apple2e")
        input.putString("viewport_keyboard_layout_id_apple_ii", "apple2plus")
        input.putString("custom_active_profile_apple_iie", "mine")

        runStep(4)
        runStep(4)

        assertEquals(mapOf<String, Any>("custom_active_profile_apple_iie" to "mine"), input.values)
    }

    @Test
    fun step4DoesNothingOnEmptySettings() {
        runStep(4)

        assertTrue(input.values.isEmpty())
    }
    // --- Step 5: Input mode VIEWPORT_KEYBOARD → SPLIT ---

    @Test
    fun step5RenamesViewportKeyboardInBothKeys() {
        input.putString("input_mode", "VIEWPORT_KEYBOARD")
        input.putString("full_return_mode", "VIEWPORT_KEYBOARD")

        runStep(5)

        assertEquals(mapOf<String, Any>("input_mode" to "SPLIT", "full_return_mode" to "SPLIT"), input.values)
    }

    @Test
    fun step5LeavesOtherModesAlone() {
        for (mode in listOf("FULL_KEYBOARD", "SPLIT", "CONTROLLER", "TOUCHSCREEN", "WORDS")) {
            input.values.clear()
            input.putString("input_mode", mode)

            runStep(5)

            assertEquals(mapOf<String, Any>("input_mode" to mode), input.values)
        }
    }

    @Test
    fun step5DoesNothingOnEmptySettingsAndIsSafeTwice() {
        runStep(5)
        assertTrue(input.values.isEmpty())

        input.putString("input_mode", "VIEWPORT_KEYBOARD")
        runStep(5)
        runStep(5)
        assertEquals(mapOf<String, Any>("input_mode" to "SPLIT"), input.values)
    }

    // --- Step 6: apple_model → machine_model ---

    /** A 0.9.0 install's IIgs (stored 2) is still the machine it starts on. */
    @Test
    fun step6CarriesTheModelOver() {
        input.putInt("apple_model", 2)

        runStep(6)

        assertEquals(mapOf<String, Any>("machine_model" to 2), input.values)
    }

    @Test
    fun step6KeepsAModelAlreadyThere() {
        input.putInt("apple_model", 2)
        input.putInt("machine_model", 0)

        runStep(6)

        assertEquals(mapOf<String, Any>("machine_model" to 0), input.values)
    }

    /** No model chosen: nothing is stored, so the app's default starts. */
    @Test
    fun step6DoesNothingOnEmptySettingsAndIsSafeTwice() {
        runStep(6)
        assertTrue(input.values.isEmpty())

        input.putInt("apple_model", 1)
        runStep(6)
        runStep(6)
        assertEquals(mapOf<String, Any>("machine_model" to 1), input.values)
    }

    // --- Step 7: apple_ii_model → apple_ii_family_model ---

    /** A II Plus (stored 1) last used on the II-to-IIe is the Apple II family's, which now takes the IIgs too. */
    @Test
    fun step7CarriesTheAppleIIModelOver() {
        input.putInt("apple_ii_model", 1)

        runStep(7)

        assertEquals(mapOf<String, Any>("apple_ii_family_model" to 1), input.values)
    }

    @Test
    fun step7KeepsAFamilyModelAlreadyThere() {
        input.putInt("apple_ii_model", 1)
        input.putInt("apple_ii_family_model", 4)

        runStep(7)

        assertEquals(mapOf<String, Any>("apple_ii_family_model" to 4), input.values)
    }

    @Test
    fun step7DoesNothingOnEmptySettingsAndIsSafeTwice() {
        runStep(7)
        assertTrue(input.values.isEmpty())

        input.putInt("apple_ii_model", 3)
        runStep(7)
        runStep(7)
        assertEquals(mapOf<String, Any>("apple_ii_family_model" to 3), input.values)
    }

    /** Catches two branches both adding the same step number. */
    @Test
    fun theRealStepListIsNumberedOneTwoThree() {
        assertNull(SettingsMigrations.numberingProblem(SettingsMigrationSteps.ALL))
    }
}
