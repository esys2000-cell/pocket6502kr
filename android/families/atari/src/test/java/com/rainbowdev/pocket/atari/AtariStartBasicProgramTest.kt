package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START A PROGRAM on libretro-atari800 on the PC, of an Atari BASIC program
 * on a disk booting Atari DOS 2.5 (from the user's disk; skipped without):
 * DOS skips the disk's AUTORUN.SYS menu, BASIC says READY, and the app
 * types RUN "D:HELLO.BAS".
 */
@Category(PcHostTest::class)
class AtariStartBasicProgramTest {
    @get:Rule val atari = AtariOnPc()

    @Test
    fun theBasicProgramRunsFromReadyInPlaceOfTheMenu() {
        val disk = atari.write("pack.atr", AtariTestDisks.bootingDos(listOf(
            "AUTORUN.SYS" to AtariPrograms.xex("THE MENU RAN"),
            "HELLO.BAS" to AtariPrograms.basic("BASIC RAN")
        )))
        atari.startGame(AtariModel.XE_130, mapOf(AtariSlots.D1.id to disk.path), run = AtariStart("HELLO.BAS", "Hello"))
        atari.typeTheStart()
        atari.awaitScreen("BASIC RAN")
        assertFalse("the menu never ran", "THE MENU RAN" in atari.screen()!!)
    }
}
