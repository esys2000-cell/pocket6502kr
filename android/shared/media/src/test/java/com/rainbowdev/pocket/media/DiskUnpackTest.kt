package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.Packing
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DiskUnpackTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val MAX = OrbSlots.ALL.maxOf { it.maxBytes }

    /** The Orb's floppies and hard disks, unpacked. */
    private val unpack = DiskUnpack(OrbSlots.FLOPPIES + OrbSlots.HARD_DISKS - Packing.FORMATS)

    /** An 800 KB image: under 400 KB once packed, so only its real size tells a family where it goes. */
    private val disk800k = ByteArray(819_200) { (it % 7).toByte() }

    private fun zip(name: String, entries: List<Pair<String, ByteArray>>): File =
        temporaryFolder.newFile(name).also { f ->
            ZipOutputStream(f.outputStream()).use { z ->
                for ((entry, bytes) in entries) {
                    z.putNextEntry(ZipEntry(entry))
                    z.write(bytes)
                    z.closeEntry()
                }
            }
        }

    @Test
    fun zipIsUnpackedWithTheInnerFormatAndRealSize() {
        val packed = zip("game.zip", listOf("readme.txt" to "hi".toByteArray(), "dir/Game.2mg" to disk800k))
        assertTrue(packed.length() < 400_000)
        val out = unpack.unpack(packed, MAX)
        assertEquals("game.zip.unpacked.2mg", out.name)
        assertArrayEquals(disk800k, out.readBytes())
        assertEquals(disk800k.size.toLong(), out.length())
    }

    /** An engine's own folder, emptied at each start, can take the disk instead. */
    @Test
    fun aZipUnpacksIntoTheFolderGiven() {
        val packed = zip("game.zip", listOf("Game.dsk" to ByteArray(4)))
        val folder = temporaryFolder.newFolder("engine")
        assertEquals(File(folder, "game.zip.unpacked.dsk"), unpack.unpack(packed, MAX, folder))
    }

    @Test
    fun gzKeepsTheNameUnderIt() {
        val packed = temporaryFolder.newFile("System.po.gz")
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        val out = unpack.unpack(packed, MAX)
        assertEquals("System.po.gz.unpacked.po", out.name)
        assertArrayEquals(disk800k, out.readBytes())
    }

    /** The bug: the app's working copy of a .gz is what KEGS gets, so its name must say what's inside. */
    @Test
    fun aGzWorkingCopyUnpacks() {
        val name = "_d1_cache." + com.rainbowdev.pocket.media.DiskSlotManager.workingExtension(OrbSlots.D1, "1942.2mg.gz")
        val packed = temporaryFolder.newFile(name)
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        assertEquals("_d1_cache.2mg.gz.unpacked.2mg", unpack.unpack(packed, MAX).name)
    }

    @Test
    fun readGivesTheDiskInsideInMemory() {
        val packed = zip("game.zip", listOf("dir/Game.po" to disk800k))
        val (name, bytes) = unpack.read(packed.name, MAX) { packed.inputStream() }
        assertEquals("Game.po", name)
        assertArrayEquals(disk800k, bytes)
    }

    @Test
    fun startGivesTheFirstBytesOfThePackedDiskOrOfAPlainFile() {
        val zipped = zip("game.zip", listOf("readme.txt" to "hi".toByteArray(), "dir/Game.2mg" to disk800k))
        val (zName, zStart) = unpack.start(zipped.name, 4) { zipped.inputStream() }
        assertEquals("Game.2mg", zName)
        assertArrayEquals(disk800k.copyOf(4), zStart)

        val gz = temporaryFolder.newFile("System.po.gz")
        GZIPOutputStream(gz.outputStream()).use { it.write(disk800k) }
        assertEquals("System.po", unpack.start(gz.name, 4) { gz.inputStream() }.first)

        val plain = temporaryFolder.newFile("Game.2mg").apply { writeBytes(disk800k) }
        val (pName, pStart) = unpack.start(plain.name, 4) { plain.inputStream() }
        assertEquals("Game.2mg", pName)
        assertArrayEquals(disk800k.copyOf(4), pStart)
    }

    /** No cap is hit and nothing past the first bytes is unpacked: a shorter file gives what it has. */
    @Test
    fun startOfAShortFileIsWhatItHas() {
        val tiny = temporaryFolder.newFile("Tiny.2mg").apply { writeBytes(byteArrayOf(1, 2)) }
        assertArrayEquals(byteArrayOf(1, 2), unpack.start(tiny.name, 4) { tiny.inputStream() }.second)
    }

    @Test(expected = IOException::class)
    fun startOfAZipWithNoDiskFails() {
        val packed = zip("docs.zip", listOf("readme.txt" to "hi".toByteArray()))
        unpack.start(packed.name, 4) { packed.inputStream() }
    }

    @Test
    fun zipWithNoDiskInsideFails() {
        val packed = zip("docs.zip", listOf("readme.txt" to "hi".toByteArray()))
        try {
            unpack.unpack(packed, MAX)
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("No disk image"))
        }
    }

    @Test
    fun aDiskPastItsDrivesLimitIsntUnpacked() {
        val packed = zip("big.zip", listOf("Big.po" to disk800k))
        try {
            unpack.unpack(packed, maxBytes = 800 * 1024 - 1)
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("big.zip"))
        }
        assertEquals(disk800k.size.toLong(), unpack.unpack(packed, maxBytes = 800 * 1024).length())
    }

    /** Old zip tools wrote names in the PC's own code page, which isn't UTF-8. */
    @Test
    fun aZipWhoseNamesArentUtf8FailsAsAnUnreadableFile() {
        val packed = temporaryFolder.newFile("old.zip")
        ZipOutputStream(packed.outputStream(), Charsets.ISO_8859_1).use { z ->
            z.putNextEntry(ZipEntry("Café.po"))
            z.write(disk800k)
            z.closeEntry()
        }
        for (read in listOf<() -> Unit>(
            { unpack.unpack(packed, MAX) },
            { unpack.start(packed.name, 4) { packed.inputStream() } },
        )) {
            try {
                read()
                fail("expected IOException")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("old.zip"))
            }
        }
    }

    @Test
    fun theDiskInsideIsTheFirstOfTheFormatsItWasGiven() {
        val packed = zip("game.zip", listOf("Game.dsk" to ByteArray(4), "Game.crt" to ByteArray(4)))
        assertEquals("Game.dsk", unpack.start(packed.name, 4) { packed.inputStream() }.first)
        assertEquals("Game.crt", DiskUnpack(setOf("crt")).start(packed.name, 4) { packed.inputStream() }.first)
    }

    /** What decides a zip's drive: its first disk of the formats given, without its folder. */
    @Test
    fun theDiskInAZipIsNamedWithoutReadingIt() {
        val packed = zip("game.zip", listOf("readme.txt" to ByteArray(4), "disks/Game.hdv" to ByteArray(4), "Game.dsk" to ByteArray(4)))
        assertEquals("Game.hdv", unpack.diskIn(packed.name) { packed.inputStream() })
        assertEquals("Game.dsk", DiskUnpack(setOf("dsk")).diskIn(packed.name) { packed.inputStream() })
        assertEquals(null, DiskUnpack(setOf("crt")).diskIn(packed.name) { packed.inputStream() })
    }
}
