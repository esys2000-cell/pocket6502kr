package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.libretro.SectorRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** START A PROGRAM through a disk's DOS ([AtariDosStart]): the sectors D1 reads with another start name in DOS.SYS. */
class AtariDosStartTest {
    private val eol = 0x9B.toByte()

    private fun disk(vararg files: Pair<String, ByteArray>) =
        requireNotNull(AtariDiskImage.of("disk.atr", AtariPrograms.dosDisk(files.toList())))

    /** DOS.SYS as D1 reads it with [reads] in place of the disk's own sectors. */
    private fun dosSysRead(disk: AtariDiskImage, reads: List<SectorRead>): ByteArray {
        val entry = AtariDos.entries(disk)!!.first { it.name == "DOS.SYS" }
        val given = reads.associateBy { it.sector }
        return AtariDos.sectors(disk, entry)!!.fold(ByteArray(0)) { bytes, sector ->
            bytes + (given[sector.number]?.bytes ?: disk.sector(sector.number)!!).copyOf(sector.used)
        }
    }

    private fun name(bytes: ByteArray, at: Int, length: Int) = String(bytes, at, length, Charsets.US_ASCII)

    @Test
    fun dosLoadsTheProgramChosenInPlaceOfAutorun() {
        val disk = disk("DOS.SYS" to AtariPrograms.dosSys(at = 10), "AUTORUN.SYS" to AtariPrograms.xex("MENU"))
        val reads = AtariDosStart.of(disk)!!.loading("SECOND.COM")
        assertEquals("one sector holds the name", 1, reads.size)
        assertEquals(1, reads.single().drive)
        val read = dosSysRead(disk, reads)
        assertEquals("D:SECOND.COM", name(read, 10, 12))
        assertEquals("ended as DOS reads a name", eol, read[22])
        assertEquals("the rest of DOS.SYS is its own", AtariPrograms.dosSys(at = 10).copyOfRange(25, 60).toList(), read.copyOfRange(25, 60).toList())
    }

    @Test
    fun aNameAcrossTwoSectorsChangesBoth() {
        val disk = disk("DOS.SYS" to AtariPrograms.dosSys(at = 120))
        val reads = AtariDosStart.of(disk)!!.loading("LONGNAME.EXE")
        assertEquals(2, reads.size)
        assertEquals("D:LONGNAME.EXE", name(dosSysRead(disk, reads), 120, 14))
    }

    @Test
    fun theDisksOwnSectorsAreLeftAsTheyWere() {
        val bytes = AtariPrograms.dosDisk(listOf("DOS.SYS" to AtariPrograms.dosSys(at = 10)))
        val disk = requireNotNull(AtariDiskImage.of("disk.atr", bytes))
        AtariDosStart.of(disk)!!.loading("SECOND.COM")
        assertEquals("D1:AUTORUN.SYS", name(AtariDos.read(disk, AtariDos.entries(disk)!!.first())!!, 10, 14))
    }

    @Test
    fun loadingNothingNamesAFileTheDiskHasnt() {
        val disk = disk("DOS.SYS" to AtariPrograms.dosSys(at = 10), "AUTORUN.SYS" to AtariPrograms.xex("MENU"))
        val read = dosSysRead(disk, AtariDosStart.of(disk)!!.loadingNothing()!!)
        assertEquals("D:NOSTART", name(read, 10, 9))
        assertNull("a disk that has it can't", AtariDosStart.of(disk("DOS.SYS" to AtariPrograms.dosSys(at = 10), "NOSTART" to ByteArray(3)))!!.loadingNothing())
    }

    @Test
    fun aDiskWithNoDosOrADosWithNoStartNameHasNoneToStartThrough() {
        assertNull("no DOS.SYS", AtariDosStart.of(disk("HELLO.COM" to AtariPrograms.xex("HELLO"))))
        assertNull("another DOS", AtariDosStart.of(disk("DOS.SYS" to AtariPrograms.dosSys(at = 10, name = "D1:STARTUP.SYS"))))
        assertNull("a boot disk", AtariDosStart.of(requireNotNull(AtariDiskImage.of("boot.atr", AtariPrograms.bootDisk("BOOT")))))
    }

    // The user's own disks (roms/atari8/unpacked): skipped without.

    @Test
    fun dos25sStartNameIsFoundOnARealDisk() {
        val disk = requireNotNull(AtariDiskImage.of("elite.atr", AtariTestDisks.bytes("Elite - Firebird Edition [V1.01].atr")))
        assertNotNull(AtariDosStart.of(disk))
    }
}
