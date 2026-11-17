package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/** [C64Machine] on the PC: typed lines reach BASIC, and a state loaded after more typing puts them back. */
@Category(PcHostTest::class)
class C64TypingAndStatesTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aStatePutsBackTheProgramTypedBeforeIt() {
        c64.start()
        c64.awaitScreen("READY.")
        c64.type("10 PRINT \"SAVED\"\n")
        val state = File(c64.folder, "state").path
        assertEquals(SaveStateResult.Done, c64.engine.saveState(state))

        c64.type("NEW\n")
        c64.type("LIST\n")
        c64.awaitRows("LIST", "", "READY.")
        assertEquals(SaveStateResult.Done, c64.engine.loadState(state))
        c64.type("LIST\n")
        c64.awaitRows("LIST", "", "10 PRINT \"SAVED\"", "READY.")
    }
}
