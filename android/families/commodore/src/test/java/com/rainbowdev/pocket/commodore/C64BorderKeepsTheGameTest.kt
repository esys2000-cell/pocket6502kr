package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/**
 * [C64Machine] on the PC: the PAL picture is VICE's, its screen and its
 * pixels' shape; VIEW → BORDER crops it to the screen and changes nothing
 * in the running C64, so a state loaded straight after stays loaded. (Changing a VICE option during play restarts the C64 a
 * frame or two later, a fresh machine in place of the game.)
 */
@Category(PcHostTest::class)
class C64BorderKeepsTheGameTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theBorderCropsToTheScreenAndAStateLoadedAfterTogglingItStays() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.assertScreenInsideBorder(C64Model.C64)
        c64.assertPixelAspectIsVices(C64Model.C64)
        c64.type("10 PRINT \"SAVED\"\n")
        val state = File(c64.folder, "state").path
        assertEquals(SaveStateResult.Done, c64.engine.saveState(state))
        c64.type("NEW\n")

        val border = c64.engine.capabilities.border!!
        border.show(false)
        c64.awaitFrame(FrameSize(320, 200))
        border.show(true)
        assertEquals(SaveStateResult.Done, c64.engine.loadState(state))
        c64.awaitC64Time(1.0)
        c64.type("LIST\n")
        c64.awaitRows("LIST", "", "10 PRINT \"SAVED\"", "READY.")
    }
}
