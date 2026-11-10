package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.core.DriveStatus
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: drive 8's light is on while its disk loads, and off once the program runs. */
@Category(PcHostTest::class)
class C64DriveLightTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun driveEightsLightShowsTheLoad() {
        val disk = c64.write("disk.d64", TestMedia.d64("DISK", "D1", listOf(Program("GAME", TestPrograms.program("LOADED", Ending.Ready)))))
        c64.start(mapOf(C64Slots.DRIVE_8.id to disk))
        val lights = c64.engine.capabilities.mediaActivity!!

        eventually(60_000) { lights.snapshot()?.slots?.get(C64Slots.DRIVE_8.id)?.takeIf { it.status == DriveStatus.READING } }
        c64.awaitScreen("LOADED")
        eventually(10_000) { lights.snapshot()?.slots?.get(C64Slots.DRIVE_8.id)?.takeIf { it.status == DriveStatus.OFF } }
    }
}
