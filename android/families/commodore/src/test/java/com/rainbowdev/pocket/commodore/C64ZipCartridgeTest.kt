package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** [C64Machine] on the PC: a zip's `.crt` in the cartridge port starts itself. */
@Category(PcHostTest::class)
class C64ZipCartridgeTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aZipOfACartridgeStartsItself() {
        val zip = TestMedia.zip("game.crt", TestMedia.crt("ZIPPED CART", startsBasic = true))
        c64.start(mapOf(C64Slots.CARTRIDGE.id to c64.write("my cartridge.zip", zip)))

        c64.awaitScreen("ZIPPED CART")
        c64.awaitScreen("READY.")
    }
}
