package com.rainbowdev.pocket.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoShaderTest {

    @Test
    fun idsAndSettingKeysNeverChange() {
        // Stored in settings and save states: renaming these loses users' choices.
        assertEquals(
            listOf("off", "sharp", "scanlines", "lcd", "curved_crt", "full_crt"),
            ShaderCatalog.all.map { it.id }
        )
        val keys = ShaderCatalog.all.flatMap { spec -> spec.settings.map { ShaderCatalog.settingKey(spec, it) } }
        assertEquals(
            listOf("scanlines.darkness", "lcd.grid", "curved_crt.curve", "full_crt.curve", "full_crt.darkness"),
            keys
        )
    }

    @Test
    fun everyShaderHasAtMostTwoSettingsAndUniqueUniforms() {
        // Keeps each settings page short enough for a landscape phone.
        for (spec in ShaderCatalog.all) {
            assertTrue(spec.id, spec.settings.size <= 2)
            assertEquals(spec.id, spec.settings.size, spec.settings.map { it.uniform }.toSet().size)
        }
    }

    @Test
    fun slidersStopShortOfExtremes() {
        val darkness = ShaderCatalog.SCANLINES.settings.single()
        assertEquals(0.8f, darkness.valueAt(100), 1e-6f)
        assertEquals(0.6f, ShaderCatalog.LCD.settings.single().valueAt(100), 1e-6f)
        assertEquals(0.25f, ShaderCatalog.FULL_CRT.settings.first().valueAt(100), 1e-6f)
    }

    @Test
    fun offIsFirstAndHasNoSettings() {
        assertEquals(ShaderCatalog.OFF, ShaderCatalog.all.first())
        assertEquals(0, ShaderCatalog.OFF.settings.size)
    }

    @Test
    fun unknownIdsAreIgnoredOrReadAsOff() {
        assertNull(ShaderCatalog.byId("from_a_newer_version"))
        assertNull(ShaderCatalog.byId(null))
        assertEquals(ShaderCatalog.OFF, ShaderCatalog.byIdOrOff("from_a_newer_version"))
    }

    @Test
    fun curveDefaultIsTheTestedValue() {
        val values = ShaderCatalog.uniformValues(ShaderCatalog.CURVED_CRT, emptyMap())
        assertArrayEquals(floatArrayOf(0.10f), values, 1e-6f)
    }

    @Test
    fun curveSliderMapsPercentToRangeAndClamps() {
        val curve = ShaderCatalog.CURVED_CRT.settings.single()
        assertEquals(0f, curve.valueAt(0), 1e-6f)
        assertEquals(0.25f, curve.valueAt(100), 1e-6f)
        assertEquals(0.25f, curve.valueAt(150), 1e-6f)
        assertEquals(0f, curve.valueAt(-5), 1e-6f)
        val values = ShaderCatalog.uniformValues(ShaderCatalog.CURVED_CRT, mapOf("curved_crt.curve" to 80))
        assertArrayEquals(floatArrayOf(0.20f), values, 1e-6f)
    }
}
