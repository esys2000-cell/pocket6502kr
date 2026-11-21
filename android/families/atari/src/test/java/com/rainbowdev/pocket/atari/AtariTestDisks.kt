package com.rainbowdev.pocket.atari

import org.junit.Assume.assumeTrue
import java.io.File

/**
 * The user's own Atari disks (roms/atari8/unpacked, never in the
 * repository), for the tests that read real ones. Without the disk a test
 * needs, it is skipped, saying so.
 */
internal object AtariTestDisks {
    /** Set by the family's build file for every test task. */
    private const val PROPERTY = "pocket.atari.disks"

    /** The disk [name]'s bytes; or the test is skipped. */
    fun bytes(name: String): ByteArray {
        val file = File(System.getProperty(PROPERTY).orEmpty(), name)
        assumeTrue("no $name in ${file.parent} (roms/atari8/unpacked)", file.isFile)
        return file.readBytes()
    }

    /**
     * A single-density disk that boots Atari DOS 2.5 (its boot sectors and
     * DOS.SYS, from the user's Elite disk) with [files] after DOS.SYS: as
     * a compilation's disk, DOS running AUTORUN.SYS when it has one.
     */
    fun bootingDos(files: List<Pair<String, ByteArray>>): ByteArray {
        val elite = requireNotNull(AtariDiskImage.of("elite.atr", bytes(DOS_25_DISK)))
        val boot = (1..3).fold(ByteArray(0)) { bytes, n -> bytes + elite.sector(n)!! }
        val dos = AtariDos.read(elite, AtariDos.entries(elite)!!.first { it.name == "DOS.SYS" })!!
        return AtariPrograms.dosDisk(listOf("DOS.SYS" to dos) + files, boot = boot)
    }

    /** The user's disk whose DOS 2.5 the PC tests boot. */
    private const val DOS_25_DISK = "Elite - Firebird Edition [V1.01].atr"
}
