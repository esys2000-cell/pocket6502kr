package com.pocket6502.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
