package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.libretro.PcHostTest
import com.rainbowdev.pocket.libretro.eventually
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * DF1 on the A500: the family's list ([AmigaMachine.GAME_FILE]: DF0's disk,
 * then DF1's) puts the second disk in the external drive, where the Amiga
 * itself reads it ([DriveOneReader], booting from DF0, reads DF1's first
 * sector through trackdisk's unit 1).
 */
@Category(PcHostTest::class)
class AmigaSecondDriveTest {
    @get:Rule val amiga = AmigaOnPc()

    @Test
    fun theListsSecondDiskIsInDf1() {
        amiga.kickstart("kick13.rom", AmigaModel.A500)
        val df0 = amiga.disk("reader.adf", DriveOneReader.adf())
        val df1 = amiga.disk("second.adf", ByteArray(901_120).also { "DF1!".toByteArray().copyInto(it) })
        amiga.start(AmigaModel.A500, amiga.disk("game.m3u", "${df0.path}\n${df1.path}\n".toByteArray()))
        eventually(timeoutMs = 30_000) { amiga.long(WritingDisk.DONE_AT)?.takeIf { it == WritingDisk.DONE } }

        assertEquals("trackdisk's unit 1 opened, then read", 0, amiga.word(DriveOneReader.READ_ERROR_AT))
        assertEquals("DF1's first sector", 0x44463121L /* "DF1!" */, amiga.long(DriveOneReader.FIRST_LONG_AT))
    }
}
