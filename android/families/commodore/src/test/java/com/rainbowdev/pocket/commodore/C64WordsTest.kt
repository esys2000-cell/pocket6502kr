package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: WORDS reads the C64's text screen through vice-libretro's memory map, where a tap lands on the picture. */
@Category(PcHostTest::class)
class C64WordsTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun wordsAreReadFromTheScreenAndTappedInsideTheBorder() {
        c64.start()
        c64.awaitScreen("READY.")
        val screen = c64.engine.capabilities.textScreen!!
        val words = eventually { screen.read()?.words()?.takeIf { "ready" in it } }
        assertEquals(listOf("commodore", "basic", "ram", "system", "bytes", "free", "ready"), words)

        // READY. is row 5, from column 0; the screen is inside the border's crop of the frame.
        val crop = C64Machine().border.crop(C64Model.C64)
        val frame = C64Machine().frameSize(C64Model.C64)
        val x = (crop.left + 2.5f * 8) / frame.width
        val y = (crop.top + 5.5f * 8) / frame.height
        assertEquals("ready", screen.read()!!.wordAt(x, y))
    }
}
