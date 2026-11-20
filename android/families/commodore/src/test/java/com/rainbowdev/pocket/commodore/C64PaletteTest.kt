package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class C64PaletteTest {
    private val modes = C64Machine().videoModes

    @Test
    fun everyC64ShowsColodoreUntilAPaletteIsPicked() {
        for (model in C64Model.entries) assertEquals(C64Palette.COLODORE, model.videoModes?.default)
    }

    @Test
    fun aPaletteIsVicesBuiltInOneOfTheSameName() {
        assertEquals(mapOf("vice_external_palette" to "colodore"), modes.options(C64Model.C64, C64Palette.COLODORE))
        assertEquals("VICE's own is its \"default\"", mapOf("vice_external_palette" to "default"), modes.options(C64Model.C64C, C64Palette.VICE))
        assertEquals(mapOf("vice_external_palette" to "palette_C64_amber"), modes.options(C64Model.C64, C64Palette.AMBER))
        assertEquals(mapOf("vice_external_palette" to "palette_C64_green"), modes.options(C64Model.C64, C64Palette.GREEN))
    }

    @Test
    fun peptoIsItsNtscVariantOnTheNtscC64() {
        assertEquals(mapOf("vice_external_palette" to "pepto-pal"), modes.options(C64Model.C64, C64Palette.PEPTO))
        assertEquals(mapOf("vice_external_palette" to "pepto-ntsc"), modes.options(C64Model.C64_NTSC, C64Palette.PEPTO))
    }

    @Test
    fun thePalettesNumbersAreClearOfTheApples() {
        // A C64 save from before each machine kept its own pick recorded the Apple's number, 0 to 6.
        for (palette in C64Palette.entries) assertTrue("${palette.label} names no Apple mode", palette.index >= 64)
    }

    @Test
    fun aModeOfAnotherMachineIsntAPalette() {
        val orbMode = OrbModel.MARK_I.videoModes!!.default
        assertThrows(IllegalStateException::class.java) { modes.options(C64Model.C64, orbMode) }
    }
}
