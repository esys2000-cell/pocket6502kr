package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.OrbSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class DiskSlotManagerHelpersTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            DiskSlotManager.sha256(ByteArrayInputStream("abc".toByteArray()))
        )
    }

    @Test
    fun copyWithSha256CopiesBytesAndHashesThem() {
        val data = ByteArray(143_360) { (it * 31).toByte() } // one 5.25" floppy
        val out = ByteArrayOutputStream()
        val hash = DiskSlotManager.copyWithSha256(ByteArrayInputStream(data), out)
        assertTrue(data.contentEquals(out.toByteArray()))
        assertEquals(DiskSlotManager.sha256(ByteArrayInputStream(data)), hash)
    }

    @Test
    fun oneChangedByteChangesTheHash() {
        val data = ByteArray(143_360)
        val before = DiskSlotManager.sha256(ByteArrayInputStream(data))
        data[70_000] = 1
        assertNotEquals(before, DiskSlotManager.sha256(ByteArrayInputStream(data)))
    }

    @Test
    fun writeFileAtomicallyReplacesTargetAndLeavesNoTemp() {
        val target = File(temp.root, "_d1_cache.dsk").apply { writeText("old") }
        DiskSlotManager.writeFileAtomically(target) { it.write("new".toByteArray()) }
        assertEquals("new", target.readText())
        assertFalse(File(temp.root, "_d1_cache.dsk.tmp").exists())
    }

    @Test
    fun writeFileAtomicallyKeepsOldTargetWhenWriteFails() {
        val target = File(temp.root, "_d1_cache.dsk").apply { writeText("old") }
        try {
            DiskSlotManager.writeFileAtomically(target) {
                it.write("partial".toByteArray())
                throw java.io.IOException("source vanished")
            }
            fail("expected failure")
        } catch (_: java.io.IOException) {
        }
        assertEquals("old", target.readText())
        assertFalse(File(temp.root, "_d1_cache.dsk.tmp").exists())
    }

    @Test
    fun copyWithSha256StopsPastTheLimitAndLeavesNoFile() {
        val target = File(temp.root, "_d1_incoming.dsk")
        try {
            DiskSlotManager.writeFileAtomically(target) { out ->
                DiskSlotManager.copyWithSha256(ByteArrayInputStream(ByteArray(1001)), out, 1000) {
                    DiskTooLargeException("big.dsk", 1000)
                }
            }
            fail("expected DiskTooLargeException")
        } catch (_: DiskTooLargeException) {
        }
        assertFalse(target.exists())
        assertFalse(File(temp.root, "_d1_incoming.dsk.tmp").exists())
    }

    @Test
    fun copyWithSha256AcceptsAFileExactlyAtTheLimit() {
        val out = ByteArrayOutputStream()
        DiskSlotManager.copyWithSha256(ByteArrayInputStream(ByteArray(1000)), out, 1000)
        assertEquals(1000, out.size())
    }

    /** A drive's working copy is of a file it takes: not another drive's. */
    @Test
    fun aWorkingCopyIsOfAFileItsDriveTakes() {
        assertEquals("crt", DiskSlotManager.workingExtension(OrbSlots.CARTRIDGE, "Blocks.CRT"))
        assertThrows(IllegalArgumentException::class.java) { DiskSlotManager.workingExtension(OrbSlots.D1, "Blocks.crt") }
        // A packed hard disk isn't a floppy's disk inside.
        assertEquals("gz", DiskSlotManager.workingExtension(OrbSlots.D1, "Total Replay.hdv.gz"))
    }

    /** A .gz keeps the disk's own extension, which both emulators go by. */
    @Test
    fun workingCopyNamesKeepAGzDisksOwnExtension() {
        assertEquals("dsk", DiskSlotManager.workingExtension(OrbSlots.D1, "Game.DSK"))
        assertEquals("dsk.gz", DiskSlotManager.workingExtension(OrbSlots.D1, "Game.dsk.gz"))
        assertEquals("2mg.gz", DiskSlotManager.workingExtension(OrbSlots.D1, "1942.2MG.GZ"))
        // Nothing (or nothing known) inside: just .gz, as before.
        assertEquals("gz", DiskSlotManager.workingExtension(OrbSlots.D1, "game.gz"))
        assertEquals("gz", DiskSlotManager.workingExtension(OrbSlots.D1, "../x.gz"))
        assertEquals("gz", DiskSlotManager.workingExtension(OrbSlots.D1, "game.zip.gz"))
        assertEquals("zip", DiskSlotManager.workingExtension(OrbSlots.D1, "game.dsk.zip"))
        try {
            DiskSlotManager.workingExtension(OrbSlots.D1, "evil.sh")
            fail("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
        }
    }
}
