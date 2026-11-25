package com.pocket6502.apple.core

import com.rainbowdev.pocket.library.Certainty
import com.rainbowdev.pocket.library.Claim
import com.rainbowdev.pocket.library.FakeMediaFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which Apple a disk is for, the II / IIe or the IIgs ([IigsDisk.claim]): by size where it says, else by its files. */
class IigsDiskTest {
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

    private val ii = AppleModel.APPLE_II_GROUP
    private val iigs = AppleModel.IIGS_GROUP

    /** Which Apple a disk of [data] named [name] is for; [size] as the listing gave it. */
    private fun claim(name: String, data: ByteArray, size: Long = data.size.toLong()) = IigsDisk.claim(FakeMediaFile(name, data, size))

    private fun hasIigsFiles(name: String, data: ByteArray): Boolean = claim(name, data, size = -1).group == iigs

    private val hardDisk = 65_535

    /** A 5.25" disk is the II's by its size: never opened, so a big folder's first UPDATE opens none (MR-d). */
    @Test
    fun aFiveAndAQuarterInchDiskIsTheIIsWithoutBeingRead() {
        for ((name, size) in listOf("Karateka.dsk" to 143_360L, "Karateka.po" to 143_360L, "Karateka.nib" to IigsDisk.NIB_BYTES)) {
            val file = FakeMediaFile(name, size = size)
            assertEquals(name, Claim(ii, Certainty.BY_SHAPE), IigsDisk.claim(file))
            assertEquals("$name isn't opened", 0, file.reads)
        }
    }

    @Test
    fun a35InchDiskIsTheIigssByItsSize() {
        for ((name, size) in listOf("Arkanoid.po" to 819_200L, "Arkanoid.2mg" to 819_264L, "Game 3.5.woz" to 1_000_000L)) {
            val file = FakeMediaFile(name, size = size)
            assertEquals(name, Claim(iigs, Certainty.BY_SHAPE), IigsDisk.claim(file))
            assertEquals(0, file.reads)
        }
    }

    /** A .nib of another size may be another machine's (a C64 nibbler dump): the II's by its name alone. */
    @Test
    fun aNibOfAnotherSizeIsTheIIsByItsNameAlone() {
        assertEquals(Claim(ii, Certainty.BY_EXTENSION), IigsDisk.claim(FakeMediaFile("Ghosts.nib", size = 333_000)))
    }

    /** A hard disk at any size, a packed disk, or one without a size from the listing: its files say. */
    @Test
    fun aHardOrPackedDiskIsRead() {
        val small = prodos(1_600, listOf(F("GAME", IigsDisk.TYPE_S16)))
        assertEquals(Claim(iigs, Certainty.BY_SIGNATURE), claim("Small.hdv", small))
        assertEquals("packed: its size says nothing", Claim(iigs, Certainty.BY_SIGNATURE), claim("Arkanoid.po", small, size = -1))
        assertEquals("a ProDOS disk without IIgs files", Claim(ii, Certainty.BY_SHAPE),
            claim("Big.po", prodos(hardDisk, listOf(F("PRODOS", 0xFF)))))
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

    /** A disk with no ProDOS volume to read: the II's by its name alone. */
    @Test
    fun unreadableOrNonProdosDisksAreTheIIsByName() {
        assertEquals(Claim(ii, Certainty.BY_EXTENSION), claim("dos.dsk", ByteArray(143_360), size = -1))
        assertEquals(Claim(ii, Certainty.BY_EXTENSION), claim("short.po", ByteArray(100), size = -1))
    }
}
