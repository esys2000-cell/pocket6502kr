package com.rainbowdev.pocket.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

/**
 * [LhaArchive] on archives made by jlha (src/test/resources/lha) from the
 * files [Inputs] makes again here: each header level and method gives back
 * the same bytes. level.bin repeats 9,000 bytes 40,000 bytes on, beyond
 * `-lh5-`'s and `-lh6-`'s windows, within `-lh7-`'s.
 */
class LhaArchiveTest {
    @get:Rule val folder = TemporaryFolder()

    private fun archive(name: String) = LhaArchive(File(javaClass.getResource("/lha/$name")!!.toURI()))

    @Test
    fun everyLevelAndMethodGivesBackTheFiles() {
        for ((name, method) in listOf("level0-lh5.lha" to LhaMethod.LH5, "level1-lh6.lha" to LhaMethod.LH6, "level2-lh7.lha" to LhaMethod.LH7)) {
            val lha = archive(name)
            assertEquals("$name's paths, folders from its headers", setOf("Game", "Game/empty", "Game/Data", "Game/Data/level.bin", "Game/readme.txt"), lha.entries.map { it.path }.toSet())
            assertArrayEquals("$name: readme.txt", Inputs.readme, lha.read(lha.find("Game/readme.txt")!!))
            assertArrayEquals("$name: level.bin, its far repeat too", Inputs.level, lha.read(lha.find("Game/Data/level.bin")!!))
            assertEquals("$name: an empty file", 0, lha.read(lha.find("game/EMPTY")!!).size)
            assertEquals("$name packs level.bin with its own method", method, lha.find("Game/Data/level.bin")!!.method)
            assertTrue("$name: folders are folders", lha.find("Game/Data")!!.isFolder)
        }
    }

    @Test
    fun anArchiveInMemoryReadsAsFromItsFile() {
        val bytes = javaClass.getResource("/lha/level1-lh6.lha")!!.readBytes()
        val lha = LhaArchive.of(bytes)
        assertEquals(archive("level1-lh6.lha").entries, lha.entries)
        assertArrayEquals(Inputs.level, lha.read(lha.find("Game/Data/level.bin")!!))
    }

    @Test
    fun aStoredFileIsReadAsItIs() {
        val lha = archive("level1-stored.lha")
        val readme = lha.entries.single { it.name == "readme.txt" }
        assertEquals(LhaMethod.STORED, readme.method)
        assertArrayEquals(Inputs.readme, lha.read(readme))
    }

    @Test
    fun aPathNotInTheArchiveIsNull() {
        assertNull(archive("level2-lh7.lha").find("Game/nothing"))
    }

    @Test
    fun aDamagedFileIsRefusedNotGivenBackWrong() {
        val damaged = folder.newFile("damaged.lha")
        val bytes = javaClass.getResource("/lha/level1-stored.lha")!!.readBytes()
        val lha = LhaArchive(damaged.apply { writeBytes(bytes) })
        val readme = lha.entries.single { it.name == "readme.txt" }
        bytes[readme.dataOffset.toInt() + 100] = (bytes[readme.dataOffset.toInt() + 100] + 1).toByte()
        damaged.writeBytes(bytes)
        try {
            LhaArchive(damaged).read(readme)
            fail("a changed byte fails the CRC")
        } catch (expected: IOException) {
            assertTrue(expected.message!!, "CRC" in expected.message!!)
        }
    }

    @Test
    fun aDamagedHeaderIsRefusedAsDamaged() {
        val good = javaClass.getResource("/lha/level1-lh6.lha")!!.readBytes()
        val damaged = listOf(
            ByteArray(40) { 1 },
            good.copyOf().also { it[0] = 3 },
            good.copyOf(good.size / 2),
            good.copyOf().also { it[7] = 0xFF.toByte(); it[8] = 0xFF.toByte(); it[9] = 0xFF.toByte() }
        )
        for (bytes in damaged) {
            try {
                LhaArchive.of(bytes)
                fail("a damaged archive is refused")
            } catch (expected: IOException) {
                // Said so, not a crash.
            }
        }
    }

    @Test
    fun anyDamageIsAnIOExceptionNeverACrash() {
        for (name in listOf("level0-lh5.lha", "level1-lh6.lha", "level1-stored.lha", "level2-lh7.lha")) {
            val good = javaClass.getResource("/lha/$name")!!.readBytes()
            // Each byte in turn set to values a damaged file has: unpacking it may fail, but only as IOException.
            for (at in good.indices) for (value in listOf(0x00, 0x7F, 0xFF)) {
                val bytes = good.copyOf().also { it[at] = value.toByte() }
                try {
                    val lha = LhaArchive.of(bytes)
                    lha.entries.forEach { lha.read(it, maxBytes = 1L shl 20) }
                } catch (expected: IOException) {
                    // Refused, as a damaged archive is.
                } catch (other: RuntimeException) {
                    fail("$name with byte $at set to $value: ${other::class.simpleName} instead of IOException")
                }
            }
        }
    }

    @Test
    fun aFileBiggerThanAllowedIsntUnpacked() {
        val lha = archive("level2-lh7.lha")
        try {
            lha.read(lha.find("Game/Data/level.bin")!!, maxBytes = 1000)
            fail("over its limit")
        } catch (expected: IOException) {
            assertTrue(expected.message!!, "more than 1000" in expected.message!!)
        }
    }

    /** The files the archives were made from (the generator in the resources' making, Python's twin). */
    private object Inputs {
        private class Lcg(var x: Long) {
            fun next(): Int {
                x = (x * 1103515245 + 12345) and 0x7fffffff
                return ((x shr 16) and 0xff).toInt()
            }
        }

        val readme: ByteArray
        val level: ByteArray

        init {
            val r = Lcg(6502)
            val words = "the quick brown fox jumps over a lazy orb with its glowing chips and keys".split(" ")
            readme = List(3000) { words[r.next() % words.size] }.joinToString(" ").toByteArray()
            val chunk = ByteArray(9000) { r.next().toByte() }
            val far = ByteArray(31000) { r.next().toByte() }
            val tail = ByteArray(5000) { (r.next() % 4).toByte() }
            level = chunk + far + chunk + tail
        }
    }
}
