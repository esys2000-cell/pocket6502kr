package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.commodore.TestMedia.Program
import com.rainbowdev.pocket.commodore.TestPrograms.Ending
import com.rainbowdev.pocket.library.StartFile
import com.rainbowdev.pocket.libretro.PcHostTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.categories.Category

/**
 * START A PROGRAM on the PC: [C64Programs] reads a `.d64` made here, and
 * the file it starts is the one that runs, not the disk's first.
 */
@Category(PcHostTest::class)
class C64StartAProgramTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun theProgramNamedStarts() {
        Collection.start(c64, "SPY VS SPY")
        c64.awaitScreen("SPIES RUN")
        assertFalse(c64.screen(), "THE MENU" in c64.screen())
    }
}

/** START A PROGRAM on the PC, for a name with bytes that can't be typed (a game a test class). */
@Category(PcHostTest::class)
class C64StartAProgramByAnyCharacterTest {
    @get:Rule val c64 = C64OnPc()

    @Test
    fun aNameWithBytesThatCantBeTypedStartsByAnyCharacterThere() {
        assertEquals(listOf("MENU", "SPY VS SPY", "RUN,ME", "RUN,ME?"), Collection.names())
        Collection.start(c64, "RUN,ME?")
        c64.awaitScreen("ODD NAME RUNS")
    }
}

/** A disk of four programs, the first a menu; the last named with a comma and a shifted A, which can't be typed in `LOAD"…"`. */
private object Collection {
    private const val FILE = "collection.d64"

    private val disk = TestMedia.d64("COLLECTION", "CO", listOf(
        Program("MENU", TestPrograms.program("THE MENU", Ending.Ready)),
        Program("SPY VS SPY", TestPrograms.program("SPIES RUN", Ending.Ready)),
        Program("RUN,ME", TestPrograms.program("NOT THIS ONE", Ending.Ready)),
        Program("", TestPrograms.program("ODD NAME RUNS", Ending.Ready), petscii = "RUN,ME".toByteArray() + 0xC1.toByte())
    ))

    fun names() = C64Programs.files(FILE, disk)!!.map { it.name }

    /** Starts [c64] with the disk in drive 8 and START A PROGRAM for its file [name], as the library starts it. */
    fun start(c64: C64OnPc, name: String) {
        val file = C64Programs.files(FILE, disk)!!.single { it.name == name }
        val start = C64Programs.start(StartFile(FILE, file.name, checkNotNull(file.startType)), name)
        c64.start(mapOf(C64Slots.DRIVE_8.id to c64.write(FILE, disk)), familyStart = start)
    }
}
