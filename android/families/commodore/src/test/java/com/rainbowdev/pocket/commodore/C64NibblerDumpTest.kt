package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.libretro.CoreFile
import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.Claim
import com.rainbowdev.pocket.library.FakeMediaFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * A nibtools dump (`.nib`) on the C64 ([C64NibblerDump]): drive 8 takes one,
 * it's recognised as the C64's by nibtools' header, and its WRITE PROTECT
 * stays ON, saying why.
 */
class C64NibblerDumpTest {
    private val rules = C64Library.rules
    private val dump = TestMedia.nib(TestMedia.d64("NIB DISK", "NB", emptyList()))

    @Test
    fun driveEightTakesADump() {
        assertTrue(C64Slots.DRIVE_8.takes("Ghosts.nib"))
    }

    @Test
    fun aDumpIsTheC64sByItsHeader() {
        val file = FakeMediaFile("Ghosts.nib", dump)
        assertEquals(listOf(Claim(C64Model.GROUP, Certainty.BY_SIGNATURE)), rules.recognize(file))
        assertEquals("the header alone is read", 1, file.reads)
    }

    /** An Apple II's `.nib` has no header: not the C64's. */
    @Test
    fun aNibWithoutTheHeaderIsntTheC64s() {
        assertEquals(emptyList<Claim>(), rules.recognize(FakeMediaFile("Karateka.nib", ByteArray(232_960))))
    }

    @Test
    fun anyOtherDiskIsTheC64sByItsName() {
        assertEquals(listOf(Claim(C64Model.GROUP, Certainty.BY_EXTENSION)), rules.recognize(FakeMediaFile("Game.d64", size = 174_848)))
    }

    /** VICE runs it from a converted copy (patch 0009 makes that read-only): its saves are refused, and the drive says why. */
    @Test
    fun aDumpsWriteProtectStaysOnSayingWhy() {
        val file = C64Machine("core.so").coreFile(C64Slots.DRIVE_8.id, "/games/Ghosts.nib", File("unused"))
        assertEquals(CoreFile("/games/Ghosts.nib", staysProtected = C64NibblerDump.STAYS_PROTECTED), file)
    }

    @Test
    fun aDiskImageGoesAsItIs() {
        assertEquals(CoreFile("/games/Game.d64"), C64Machine("core.so").coreFile(SlotId(8), "/games/Game.d64", File("unused")))
    }
}
