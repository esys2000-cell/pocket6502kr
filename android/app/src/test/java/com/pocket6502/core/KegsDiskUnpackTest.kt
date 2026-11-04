package com.pocket6502.core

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

class KegsDiskUnpackTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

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
        val out = KegsDiskUnpack.unpack(packed)
        assertEquals("game.zip.unpacked.2mg", out.name)
        assertArrayEquals(disk800k, out.readBytes())
        assertEquals(KegsDiskPlacement.SLOT_35, KegsDiskPlacement.slotFor(out.length()))
    }

    @Test
    fun gzKeepsTheNameUnderIt() {
        val packed = temporaryFolder.newFile("System.po.gz")
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        val out = KegsDiskUnpack.unpack(packed)
        assertEquals("System.po.gz.unpacked.po", out.name)
        assertArrayEquals(disk800k, out.readBytes())
    }

    /** The bug: the app's working copy of a .gz is what KEGS gets, so its name must say what's inside. */
    @Test
    fun aGzWorkingCopyUnpacks() {
        val name = "_d1_cache." + com.pocket6502.disk.DiskSlotManager.workingExtension("1942.2mg.gz")
        val packed = temporaryFolder.newFile(name)
        GZIPOutputStream(packed.outputStream()).use { it.write(disk800k) }
        assertEquals("_d1_cache.2mg.gz.unpacked.2mg", KegsDiskUnpack.unpack(packed).name)
    }

    @Test
    fun readGivesTheDiskInsideInMemory() {
        val packed = zip("game.zip", listOf("dir/Game.po" to disk800k))
        val (name, bytes) = KegsDiskUnpack.read(packed.name) { packed.inputStream() }
        assertEquals("Game.po", name)
        assertArrayEquals(disk800k, bytes)
    }

    @Test
    fun zipWithNoDiskInsideFails() {
        val packed = zip("docs.zip", listOf("readme.txt" to "hi".toByteArray()))
        try {
            KegsDiskUnpack.unpack(packed)
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.contains("No disk image"))
        }
    }

    @Test
    fun deleteUnpackedRemovesTheCopy() {
        val packed = zip("game.zip", listOf("Game.dsk" to ByteArray(143_360)))
        val out = KegsDiskUnpack.unpack(packed)
        assertTrue(out.exists())
        KegsDiskUnpack.deleteUnpacked(packed)
        assertFalse(out.exists())
        assertTrue(packed.exists())
    }

    @Test
    fun onlyZipAndGzArePacked() {
        assertTrue(KegsDiskUnpack.isPacked("/x/a.ZIP"))
        assertTrue(KegsDiskUnpack.isPacked("/x/a.po.gz"))
        assertFalse(KegsDiskUnpack.isPacked("/x/a.2mg"))
        assertFalse(KegsDiskUnpack.isPacked("/x/a.woz"))
    }
}
