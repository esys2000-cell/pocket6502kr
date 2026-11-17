package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/** vice-libretro on the PC: an 8K cartridge starts by itself at power on. */
@Category(PcHostTest::class)
class ViceCartridgeTest {
    @get:Rule val vice = ViceOnPc()

    @Test
    fun aCartridgeStartsAtPowerOn() {
        vice.start(vice.write("cart.crt", TestMedia.crt("CARTRIDGE OK")))

        vice.awaitScreen("CARTRIDGE OK")
    }
}
