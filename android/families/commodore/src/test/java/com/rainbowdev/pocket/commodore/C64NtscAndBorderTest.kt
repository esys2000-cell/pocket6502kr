package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * [C64Machine] on the PC: the NTSC model is an American C64 with its
 * shorter frame, and VIEW → BORDER takes the border off and puts it back
 * during play, the frame the size [C64Machine.frameSize] says.
 */
@Category(PcHostTest::class)
class C64NtscAndBorderTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theNtscC64sFrameWithItsBorderAndWithout() {
        c64.start(model = C64Model.C64_NTSC)
        c64.awaitScreen("READY.")
        assertEquals("the KERNAL's PAL flag", 0, c64.peek(PAL_FLAG))

        val machine = C64Machine()
        awaitFrame(machine.frameSize(C64Model.C64_NTSC, showBorder = true))
        c64.engine.capabilities.border!!.show(false)
        awaitFrame(machine.frameSize(C64Model.C64_NTSC, showBorder = false))
        c64.engine.capabilities.border!!.show(true)
        awaitFrame(machine.frameSize(C64Model.C64_NTSC, showBorder = true))
    }

    private fun awaitFrame(size: FrameSize) {
        try {
            eventually(30_000) { frame().takeIf { it == size } }
        } catch (late: IllegalStateException) {
            throw AssertionError("the frame stayed ${frame()}, not $size", late)
        }
    }

    private fun frame(): FrameSize? = c64.engine.snapshotFrame()?.let { FrameSize(it[0], it[1]) }

    private companion object {
        /** $02A6: 1 on a PAL C64, 0 on an NTSC one. */
        const val PAL_FLAG = 0x02A6
    }
}
