package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: VIEW → VIDEO's palettes ([C64Palette]) recolour the
 * running C64 at once, and change nothing else in it: a program typed in
 * before is still there after (most VICE options restart the C64 when they
 * change during play; its palette doesn't).
 */
@Category(PcHostTest::class)
class C64PalettesRecolourTest {
    @get:Rule val c64 = C64OnPc()

    private fun border(frame: Frame) = frame.at(0, 0)

    @Test
    fun eachPaletteRecoloursTheRunningC64AndKeepsItsProgram() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type("10 PRINT \"KEPT\"\n")
        val modes = c64.engine.capabilities.videoModes!!

        assertEquals(C64Palette.VICE.index, modes.set(C64Palette.VICE.index))
        c64.awaitC64Time(0.5)
        val vice = border(c64.awaitFrame("VICE's own") { true })
        val shown = mutableMapOf(C64Palette.VICE to vice)
        for (palette in C64Palette.entries - C64Palette.VICE) {
            assertEquals(palette.index, modes.set(palette.index))
            val frame = c64.awaitFrame("in ${palette.label}'s colours") { border(it) !in shown.values }
            shown[palette] = border(frame)
        }
        assertEquals("every palette its own light blue border", C64Palette.entries.size, shown.values.toSet().size)

        modes.set(C64Palette.VICE.index)
        c64.awaitFrame("back in VICE's own colours") { border(it) == vice }
        c64.type("LIST\n")
        c64.awaitRows("LIST", "", "10 PRINT \"KEPT\"", "READY.")
    }
}
