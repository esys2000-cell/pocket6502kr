package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: the NTSC model is an American C64 with its
 * shorter frame and narrower pixels, and VIEW → BORDER crops it to the
 * screen and puts the border back during play.
 */
@Category(PcHostTest::class)
class C64NtscAndBorderTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theNtscC64sFrameWithItsBorderAndWithout() {
        c64.start(model = C64Model.C64_NTSC)
        c64.awaitScreen("READY.")
        assertEquals("the KERNAL's PAL flag", 0, c64.peek(PAL_FLAG))

        c64.assertScreenInsideBorder(C64Model.C64_NTSC)
        c64.assertPixelAspectIsVices(C64Model.C64_NTSC)
        c64.engine.capabilities.border!!.show(false)
        c64.awaitFrame(FrameSize(320, 200))
        c64.engine.capabilities.border!!.show(true)
        c64.awaitFrame(FrameSize(384, 247))
    }

    private companion object {
        /** $02A6: 1 on a PAL C64, 0 on an NTSC one. */
        const val PAL_FLAG = 0x02A6
    }
}
