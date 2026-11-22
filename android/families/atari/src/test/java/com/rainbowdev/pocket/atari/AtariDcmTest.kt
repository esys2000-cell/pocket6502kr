package com.rainbowdev.pocket.atari

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream

/** A DiskComm `.dcm` unpacked to its sectors ([AtariDcm]), as the core unpacks one to play it. */
class AtariDcmTest {
    private val files = listOf(
        "HELLO.COM" to AtariPrograms.xex("HELLO"),
        // More than a sector, with runs a coding can shorten.
        "NOTES" to ByteArray(300) { if (it < 150) 0x20 else ('A'.code + it % 26).toByte() }
    )

    private fun image(name: String, bytes: ByteArray) = requireNotNull(AtariDiskImage.of(name, bytes)) { "$name isn't an image" }

    private fun assertSameDisk(atr: ByteArray, dcm: ByteArray) {
        val expected = image("disk.atr", atr)
        val unpacked = image("disk.dcm", dcm)
        assertEquals("the sector size", expected.sectorSize, unpacked.sectorSize)
        assertEquals("the sectors", expected.sectors, unpacked.sectors)
        for (n in 1..expected.sectors) assertArrayEquals("sector $n", expected.sector(n), unpacked.sector(n))
    }

    @Test
    fun aSingleDensityDcmIsTheDiskItWasPackedFrom() {
        val atr = AtariPrograms.dosDisk(files)
        assertSameDisk(atr, AtariPrograms.dcm(atr))
    }

    @Test
    fun aDoubleDensityDcmKeepsItsFirstThreeSectorsShort() {
        val atr = AtariPrograms.dosDisk(files, sectorSize = 256)
        assertSameDisk(atr, AtariPrograms.dcm(atr))
    }

    @Test
    fun aDcmInSeveralPassesIsOneDisk() {
        val atr = AtariPrograms.dosDisk(files)
        assertSameDisk(atr, AtariPrograms.dcm(atr, passes = 3))
    }

    @Test
    fun aDcmsDos2FilesAreListedForProgramsOnDisk() {
        val listed = AtariDosPrograms.files("Pack.dcm", AtariPrograms.dcm(AtariPrograms.dosDisk(files)))
        assertEquals(listOf("HELLO.COM", "NOTES"), listed?.map { it.name })
        assertNotNull("HELLO.COM is a program", listed!!.first().startType)
    }

    // Each coding (atari800's compfile.c, dcm_pass), against a first sector of 0..127.

    private val base = ByteArray(128) { it.toByte() }

    /** A one-pass single-density archive: sector 1 whole, then sector 2 as [coding] with [data]. */
    private fun secondSector(coding: Int, vararg data: Int): ByteArray? {
        val dcm = ByteArrayOutputStream().apply {
            write(0xFA); write(0x81)
            write(1); write(0)
            write(0x80 or 0x47); write(base)
            write(0x80 or coding); data.forEach { write(it) }
            write(0x45)
        }.toByteArray()
        return AtariDiskImage.of("disk.dcm", dcm)?.sector(2)
    }

    @Test
    fun aChangedStartReplacesTheFirstBytesGivenBackwards() {
        val expected = base.copyOf().also { it[0] = 0x0A; it[1] = 0x0B; it[2] = 0x0C }
        assertArrayEquals(expected, secondSector(0x41, 2, 0x0C, 0x0B, 0x0A))
    }

    @Test
    fun aDosSectorIsOneByteRepeatedThenItsLinks() {
        val expected = ByteArray(128) { 0x55 }.also { byteArrayOf(0x55, 1, 2, 3, 4).copyInto(it, 123) }
        assertArrayEquals(expected, secondSector(0x42, 0x55, 1, 2, 3, 4))
    }

    @Test
    fun runsAlternateCopiedBytesAndARepeatedOne() {
        // Bytes 0..1 copied, 2..99 all 0x20, 100..127 copied (to 128, the sector's end).
        val copied = IntArray(28) { 0x30 + it }
        val expected = ByteArray(128) { 0x20 }.also {
            it[0] = 0x41; it[1] = 0x42
            copied.forEachIndexed { i, b -> it[100 + i] = b.toByte() }
        }
        assertArrayEquals(expected, secondSector(0x43, 2, 0x41, 0x42, 100, 0x20, 128, *copied))
    }

    @Test
    fun aChangedEndReplacesTheBytesFromItsOffset() {
        val expected = base.copyOf().also { it[126] = 0x0A; it[127] = 0x0B }
        assertArrayEquals(expected, secondSector(0x44, 126, 0x0A, 0x0B))
    }

    @Test
    fun theSameIsTheSectorBefore() {
        assertArrayEquals(base, secondSector(0x46))
    }

    // Archives that aren't, or stop short.

    @Test
    fun aDisksSectorsPastTheArchivesLastAreBlank() {
        val image = image("disk.dcm", AtariPrograms.dcm(AtariPrograms.dosDisk(emptyList())))
        assertEquals("a single-density disk's 720", 720, image.sectors)
        assertArrayEquals(ByteArray(128), image.sector(720))
    }

    @Test
    fun anArchiveThatStopsShortIsNoDisk() {
        val dcm = AtariPrograms.dcm(AtariPrograms.dosDisk(files))
        assertNull(AtariDiskImage.of("disk.dcm", dcm.copyOf(dcm.size - 10)))
    }

    @Test
    fun anotherKindOfFileOrALaterPassFirstIsNoDisk() {
        val dcm = AtariPrograms.dcm(AtariPrograms.dosDisk(files))
        assertNull("not a DCM", AtariDiskImage.of("disk.dcm", AtariPrograms.dosDisk(files)))
        assertNull("pass two first", AtariDiskImage.of("disk.dcm", dcm.copyOf().also { it[1] = (it[1].toInt() + 1).toByte() }))
        assertNull("an unknown coding", secondSector(0x48))
        assertNull("a changed end past the sector", secondSector(0x44, 128))
    }
}
