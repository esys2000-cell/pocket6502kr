package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * PUAE on the PC tells where each drive's head is (its patch 0001): read
 * to its end ([ReadingDisk]), DF0's head is on the last cylinder, 79, on
 * one side or the other; DF1, with no disk, says nothing.
 */
@Category(PcHostTest::class)
class AmigaDriveHeadTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun aDiskReadToItsEndLeavesTheHeadOnTheLastCylinder() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        amiga.start(AmigaModel.A500, amiga.disk("read.adf", ReadingDisk.adf()), fastLoading = true)
        eventually(timeoutMs = 60_000) { amiga.long(WritingDisk.DONE_AT)?.takeIf { it == WritingDisk.DONE } }

        val head = eventually(timeoutMs = 5_000) { amiga.process.head(DF0) }
        assertEquals("the last cylinder read", LAST_CYLINDER, head.track)
        assertTrue("a two-sided drive: side ${head.side}", head.side in 0..1)
        assertNull("DF1 has no disk", amiga.process.head(DF1))
    }

    private companion object {
        const val DF0 = 1
        const val DF1 = 2
        const val LAST_CYLINDER = 79
    }
}
