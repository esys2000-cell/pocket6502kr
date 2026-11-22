package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.roms.RomSpec
import org.junit.Assume.assumeTrue
import java.io.File

/**
 * The user's own Atari ROMs (roms/atari8/os, never in the repository), for
 * the tests that boot on them. Without them a test is skipped, saying so.
 */
internal object AtariTestRoms {
    /** Set by the family's build file for every test task. */
    private const val PROPERTY = "pocket.atari.roms"

    /** The folder, as the app's ROM folder copy would be: each ROM under its name; or the test is skipped. */
    val folder: File
        get() = File(System.getProperty(PROPERTY).orEmpty()).also { folder ->
            AtariRoms.catalog.specs.forEach { assumeTrue("no ${it.canonicalName} in $folder (roms/atari8/os)", File(folder, it.canonicalName).isFile) }
        }

    /** The last [count] bytes of [spec]: what the CPU sees at the top of the ROM's space. */
    fun tail(spec: RomSpec, count: Int): List<Int> = File(folder, spec.canonicalName).readBytes().takeLast(count).map { it.toInt() and 0xFF }
}
