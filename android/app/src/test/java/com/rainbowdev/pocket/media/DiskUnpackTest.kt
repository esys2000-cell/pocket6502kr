package com.rainbowdev.pocket.media

import com.pocket6502.core.AppleSlots
import com.pocket6502.core.KegsDiskPlacement
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val MAX = AppleSlots.LARGEST_DISK_BYTES

    /** An 800 KB 3.5" image: under 400 KB once packed, but it must still go to slot 5. */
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
        val out = DiskUnpack.unpack(packed, MAX)
        assertEquals("game.zip.unpacked.2mg", out.name)
        assertArrayEquals(disk800k, out.readBytes())
        assertEquals(KegsDiskPlacement.SLOT_35, KegsDiskPlacement.slotFor(out.length()))
    }

    @Test
    fun gzKeepsTheNameUnderIt() {
        val packed = temporaryFolder.newFile("System.po.gz")
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        val out = DiskUnpack.unpack(packed, MAX)
        assertEquals("System.po.gz.unpacked.po", out.name)
        assertArrayEquals(disk800k, out.readBytes())
    }

    /** The bug: the app's working copy of a .gz is what KEGS gets, so its name must say what's inside. */
    @Test
    fun aGzWorkingCopyUnpacks() {
        val name = "_d1_cache." + com.rainbowdev.pocket.media.DiskSlotManager.workingExtension("1942.2mg.gz")
        val packed = temporaryFolder.newFile(name)
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        assertEquals("_d1_cache.2mg.gz.unpacked.2mg", DiskUnpack.unpack(packed, MAX).name)
    }

    @Test
    fun readGivesTheDiskInsideInMemory() {
        val packed = zip("game.zip", listOf("dir/Game.po" to disk800k))
        val (name, bytes) = DiskUnpack.read(packed.name, MAX) { packed.inputStream() }
        assertEquals("Game.po", name)
        assertArrayEquals(disk800k, bytes)
    }

    @Test
    fun startGivesTheFirstBytesOfThePackedDiskOrOfAPlainFile() {
        val zipped = zip("game.zip", listOf("readme.txt" to "hi".toByteArray(), "dir/Game.2mg" to disk800k))
        val (zName, zStart) = DiskUnpack.start(zipped.name, 4) { zipped.inputStream() }
        assertEquals("Game.2mg", zName)
        assertArrayEquals(disk800k.copyOf(4), zStart)

        val gz = temporaryFolder.newFile("System.po.gz")
        GZIPOutputStream(gz.outputStream()).use { it.write(disk800k) }
        assertEquals("System.po", DiskUnpack.start(gz.name, 4) { gz.inputStream() }.first)

        val plain = temporaryFolder.newFile("Game.2mg").apply { writeBytes(disk800k) }
        val (pName, pStart) = DiskUnpack.start(plain.name, 4) { plain.inputStream() }
        assertEquals("Game.2mg", pName)
        assertArrayEquals(disk800k.copyOf(4), pStart)
    }

    /** No cap is hit and nothing past the first bytes is unpacked: a shorter file gives what it has. */
    @Test
    fun startOfAShortFileIsWhatItHas() {
        val tiny = temporaryFolder.newFile("Tiny.2mg").apply { writeBytes(byteArrayOf(1, 2)) }
        assertArrayEquals(byteArrayOf(1, 2), DiskUnpack.start(tiny.name, 4) { tiny.inputStream() }.second)
    }

    @Test(expected = IOException::class)
    fun startOfAZipWithNoDiskFails() {
        val packed = zip("docs.zip", listOf("readme.txt" to "hi".toByteArray()))
        DiskUnpack.start(packed.name, 4) { packed.inputStream() }
    }

    @Test
    fun zipWithNoDiskInsideFails() {
        val packed = zip("docs.zip", listOf("readme.txt" to "hi".toByteArray()))
        try {
            DiskUnpack.unpack(packed, MAX)
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("No disk image"))
        }
    }

    @Test
    fun aDiskPastItsDrivesLimitIsntUnpacked() {
        val packed = zip("big.zip", listOf("Big.po" to disk800k))
        try {
            DiskUnpack.unpack(packed, maxBytes = 800 * 1024 - 1)
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("big.zip"))
        }
        assertEquals(disk800k.size.toLong(), DiskUnpack.unpack(packed, maxBytes = 800 * 1024).length())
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
            { DiskUnpack.unpack(packed, MAX) },
            { DiskUnpack.start(packed.name, 4) { packed.inputStream() } },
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
    fun deleteUnpackedRemovesTheCopy() {
        val packed = zip("game.zip", listOf("Game.dsk" to ByteArray(143_360)))
        val out = DiskUnpack.unpack(packed, MAX)
        assertTrue(out.exists())
        DiskUnpack.deleteUnpacked(packed)
        assertFalse(out.exists())
        assertTrue(packed.exists())
    }

    @Test
    fun onlyZipAndGzArePacked() {
        assertTrue(DiskUnpack.isPacked("/x/a.ZIP"))
        assertTrue(DiskUnpack.isPacked("/x/a.po.gz"))
        assertFalse(DiskUnpack.isPacked("/x/a.2mg"))
        assertFalse(DiskUnpack.isPacked("/x/a.woz"))
    }
}
