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
}
