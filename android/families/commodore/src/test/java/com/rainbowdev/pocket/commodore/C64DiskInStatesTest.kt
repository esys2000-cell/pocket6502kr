package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category
import java.io.File

/** [C64Machine] on the PC: a state saved with disk one in, loaded after disk two went in, puts disk one back in drive 8. */
@Category(PcHostTest::class)
class C64DiskInStatesTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aStatePutsBackTheDiskItWasSavedWith() {
        val one = c64.write("disk1.d64", TestMedia.d64("DISK ONE", "D1", listOf(Program("ONE", TestPrograms.program("DISK ONE", Ending.Ready)))))
        val two = c64.write("disk2.d64", TestMedia.d64("DISK TWO", "D2", listOf(Program("TWO", TestPrograms.program("DISK TWO", Ending.Ready)))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to one))
        c64.awaitScreen("READY.")
        val state = File(c64.folder, "state").path
        assertEquals(SaveStateResult.Done, c64.engine.saveState(state))

        assertEquals(0, c64.engine.insert(C64Slots.DRIVE_8.id, two.path))
        assertEquals(SaveStateResult.Done, c64.engine.loadState(state))
        c64.awaitC64Time(2.5)
        c64.listDirectory()
        c64.awaitScreen("\"DISK ONE")
    }
}
