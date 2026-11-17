package com.pocket6502.apple.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile

class IigsDiskTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    /** A file in a disk's directory: its name and ProDOS file type. */
    private data class F(val name: String, val type: Int = 0x06)

    /**
     * A ProDOS disk of [blocks] blocks: [top] in the top directory, and a
     * SYSTEM directory holding [system] when it isn't null.
     */
    private fun prodos(blocks: Int, top: List<F>, system: List<F>? = null): ByteArray {
        val d = ByteArray(blocks * 512)
        fun entry(block: Int, index: Int, storage: Int, name: String, type: Int = 0, key: Int = 0) {
            val e = block * 512 + 4 + index * 39
            d[e] = ((storage shl 4) or name.length).toByte()
            name.forEachIndexed { i, c -> d[e + 1 + i] = c.code.toByte() }
            d[e + 0x10] = type.toByte()
            d[e + 0x11] = (key and 0xFF).toByte(); d[e + 0x12] = (key shr 8).toByte()
        }
        entry(2, 0, 0xF, "VOL")
        d[2 * 512 + 0x29] = (blocks and 0xFF).toByte(); d[2 * 512 + 0x2A] = (blocks shr 8).toByte()
        top.forEachIndexed { i, f -> entry(2, i + 1, 1, f.name, f.type) }
        if (system != null) {
            entry(2, top.size + 1, 0xD, "SYSTEM", key = 6)
            entry(6, 0, 0xE, "SYSTEM")
            system.forEachIndexed { i, f -> entry(6, i + 1, 2, f.name, f.type) }
        }
        return d
    }

    private fun hasIigsFiles(name: String, data: ByteArray): Boolean {
        val file = File(temporaryFolder.root, name).apply { writeBytes(data) }
        return RandomAccessFile(file, "r").channel.use { IigsDisk.hasIigsFiles(name, it) }
    }

    private val hardDisk = 65_535

    @Test
    fun a35InchDiskIsAIigsDiskByItsSize() {
        assertTrue(IigsDisk.isThreeAndAHalf("Arkanoid.po", 819_200))
        assertTrue(IigsDisk.isThreeAndAHalf("Arkanoid.2mg", 819_264))
        assertTrue(IigsDisk.isThreeAndAHalf("Game 3.5.woz", 1_000_000))
    }

    @Test
    fun otherSizesAndNamesAreNotByTheirSize() {
        assertFalse(IigsDisk.isThreeAndAHalf("Karateka.dsk", 143_360))
        assertFalse(IigsDisk.isThreeAndAHalf("Total Replay.hdv", 33_553_920))
        assertFalse(IigsDisk.isThreeAndAHalf("Big.po", 33_553_920))
        // A .hdv is a hard disk at any size; a packed disk's size says nothing.
        assertFalse(IigsDisk.isThreeAndAHalf("Small.hdv", 819_200))
        assertFalse(IigsDisk.isThreeAndAHalf("Arkanoid.zip", 819_200))
        // No size from the listing.
        assertFalse(IigsDisk.isThreeAndAHalf("Arkanoid.po", -1))
    }

    @Test
    fun anS16ProgramMakesAHardDiskAIigsDisk() {
        assertTrue(hasIigsFiles("gs.hdv", prodos(hardDisk, listOf(F("PRODOS", 0xFF), F("GAME", IigsDisk.TYPE_S16)))))
        assertTrue(hasIigsFiles("gs.hdv", prodos(hardDisk, listOf(F("PRODOS", 0xFF)), system = listOf(F("FINDER", IigsDisk.TYPE_S16)))))
    }

    @Test
    fun gsosMakesAHardDiskAIigsDisk() {
        assertTrue(hasIigsFiles("gsos.hdv", prodos(hardDisk, listOf(F("PRODOS", 0xFF)), system = listOf(F("START.GS.OS", 0xB3)))))
        assertTrue(hasIigsFiles("gsos.hdv", prodos(hardDisk, listOf(F("PRODOS", 0xFF)), system = listOf(F("START.GS.OS", 0x06)))))
    }

    /** Total Replay and other Apple II hard disks stay on the II / IIe. */
    @Test
    fun anAppleIIHardDiskIsNot() {
        assertFalse(hasIigsFiles("Total Replay.hdv", prodos(hardDisk,
            listOf(F("PRODOS", 0xFF), F("TOTAL.REPLAY", 0xFF), F("GAMES", 0x06)),
            system = listOf(F("CLOCK", 0x06)))))
    }

    @Test
    fun unreadableOrNonProdosDisksAreNot() {
        assertFalse(hasIigsFiles("dos.dsk", ByteArray(143_360)))
        assertFalse(hasIigsFiles("odd.nib", prodos(280, listOf(F("GAME", IigsDisk.TYPE_S16)))))
        assertFalse(hasIigsFiles("short.po", ByteArray(100)))
    }
}
