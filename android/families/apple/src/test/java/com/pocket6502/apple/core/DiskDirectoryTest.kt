package com.pocket6502.apple.core

import com.rainbowdev.pocket.library.DiskFile
import com.rainbowdev.pocket.library.FileType
import com.rainbowdev.pocket.library.ProgramSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiskDirectoryTest {

    private val size = 35 * 16 * 256

    /** Block half h of a track holds DOS sector halves[h] (Beneath Apple ProDOS). */
    private val halves = intArrayOf(0, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1, 15)

    /** A DOS-order image with a DOS 3.3 catalog of [names] on track 17. */
    private fun dos33(names: List<String>, types: List<Int> = emptyList()): ByteArray {
        val d = ByteArray(size)
        fun at(t: Int, s: Int) = (t * 16 + s) * 256
        val vtoc = at(17, 0)
        d[vtoc + 1] = 17; d[vtoc + 2] = 15; d[vtoc + 3] = 3; d[vtoc + 0x35] = 16
        var sector = 15
        names.chunked(7).forEachIndexed { ci, chunk ->
            val o = at(17, sector)
            val last = ci == (names.size - 1) / 7
            d[o + 1] = if (last) 0 else 17
            d[o + 2] = if (last) 0 else (sector - 1).toByte()
            chunk.forEachIndexed { i, name ->
                val e = o + 0x0B + i * 35
                d[e] = 18; d[e + 2] = types.getOrElse(ci * 7 + i) { 0x84 }.toByte()
                for (k in 0 until 30) d[e + 3 + k] = ((name.getOrElse(k) { ' ' }.code) or 0x80).toByte()
            }
            sector--
        }
        return d
    }

    /** A ProDOS-order image (blocks in order) with [names] in the volume directory. */
    private fun prodos(names: List<String>, sub: Pair<String, List<String>>? = null): ByteArray {
        val d = ByteArray(size)
        fun entry(block: Int, i: Int, storage: Int, name: String, key: Int = 0) {
            val e = block * 512 + 4 + i * 39
            d[e] = ((storage shl 4) or name.length).toByte()
            name.forEachIndexed { k, c -> d[e + 1 + k] = c.code.toByte() }
            d[e + 0x11] = key.toByte()
        }
        entry(2, 0, 0xF, "GAMES")
        val all = names + listOfNotNull(sub?.first)
        all.forEachIndexed { i, n ->
            if (sub != null && n == sub.first) entry(2, i + 1, 0xD, n, key = 6) else entry(2, i + 1, 1, n)
        }
        if (sub != null) {
            entry(6, 0, 0xE, sub.first)
            sub.second.forEachIndexed { i, n -> entry(6, i + 1, 1, n) }
        }
        return d
    }

    /** The same disk with its sectors in the other order. */
    private fun swapOrder(d: ByteArray, toDosOrder: Boolean): ByteArray {
        val out = ByteArray(size)
        for (t in 0 until 35) for (h in 0 until 16) {
            val po = (t * 16 + h) * 256
            val dos = (t * 16 + halves[h]) * 256
            if (toDosOrder) d.copyInto(out, dos, po, po + 256) else d.copyInto(out, po, dos, dos + 256)
        }
        return out
    }

    @Test
    fun readsADos33Catalog() {
        val names = listOf("HELLO", "CHOPLIFTER", "STAR BLAZER", "ROBOT BATTLE", "NIGHT CRAWLER", "A", "B", "C", "D")
        assertEquals(names, DiskDirectory.files("x.dsk", dos33(names)))
    }

    @Test
    fun readsADos33DiskSavedInProdosOrder() {
        val names = listOf("HELLO", "AIRCARS")
        assertEquals(names, DiskDirectory.files("x.po", swapOrder(dos33(names), toDosOrder = false)))
    }

    @Test
    fun readsAProdosDiskEitherOrder() {
        val po = prodos(listOf("PRODOS", "TAXMAN.SYSTEM", "LEVEL1"), sub = "DATA" to listOf("SCORES"))
        val want = listOf("PRODOS", "TAXMAN.SYSTEM", "LEVEL1", "DATA/SCORES")
        assertEquals(want, DiskDirectory.files("x.po", po))
        assertEquals(want, DiskDirectory.files("x.dsk", swapOrder(po, toDosOrder = true)))
    }

    @Test
    fun noDirectoryNoList() {
        assertNull(DiskDirectory.files("x.dsk", ByteArray(size)))
        assertNull(DiskDirectory.files("x.nib", ByteArray(232960)))
        assertNull(DiskDirectory.files("x.dsk", ByteArray(1000)))
    }

    /** Hard disks are typing only: never read, whatever they're called. */
    @Test
    fun hardDisksAreNotRead() {
        val po = prodos(listOf("PRODOS", "GAME"))
        val hd = po + ByteArray(32 * 1024 * 1024 - size)
        assertEquals(false, "hdv" in DiskDirectory.EXTENSIONS)
        assertNull(DiskDirectory.files("games.hdv", hd))
        assertNull(DiskDirectory.files("games.po", hd))
        val header = ByteArray(64).also {
            "2IMG".forEachIndexed { i, c -> it[i] = c.code.toByte() }
            it[12] = 1; it[24] = 64
            val n = hd.size
            it[28] = n.toByte(); it[29] = (n shr 8).toByte(); it[30] = (n shr 16).toByte(); it[31] = (n shr 24).toByte()
        }
        assertNull(DiskDirectory.files("games.2mg", header + hd))
        // the same directory on a floppy is read
        assertEquals(listOf("PRODOS", "GAME"), DiskDirectory.files("games.po", po))
    }

    /** Apple's [AppleLibrary.programs]: DOS 3.3 files DOS can start carry their type; ProDOS's and the rest don't. */
    @Test
    fun appleProgramsStartOnlyTheDos33FilesDosStarts() {
        val dos = AppleLibrary.programs.files("x.dsk", dos33(listOf("HELLO", "SHAPES", "PUCK"), listOf(0x02, 0x08, 0x01)))
        assertEquals(listOf(DiskFile("HELLO", FileType("A")), DiskFile("SHAPES", null), DiskFile("PUCK", FileType("I"))), dos)
        val pro = AppleLibrary.programs.files("x.po", prodos(listOf("PRODOS", "GAME")))
        assertEquals(listOf(DiskFile("PRODOS", null), DiskFile("GAME", null)), pro)
    }

    /** The titles [DiskDirectory.suggestionsFrom] offers, without their files. */
    private fun titles(files: List<String>) = DiskDirectory.suggestionsFrom(files).map { it.title }

    @Test
    fun suggestionsLeaveOutSystemFiles() {
        assertEquals(listOf("Hello", "Star Blazer", "Robot Battle"),
            titles(listOf("HELLO", "DOS", "STAR.BLAZER", "ROBOT BATTLE")))
        // the only .SYSTEM loader is the game
        assertEquals(listOf("Taxman", "Cartoons"),
            titles(listOf("PRODOS", "TAXMAN.SYSTEM", "CARTOONS")))
        assertEquals(listOf("Cartoons"),
            titles(listOf("PRODOS", "BASIC.SYSTEM", "CARTOONS")))
        // numbers are part of a file's name, not disk numbers
        assertEquals(listOf("Nep2", "Level1", "Level2"),
            titles(listOf("NEP2", "LEVEL1", "LEVEL2")))
    }

    /** START A PROGRAM needs each file's type: DOS 3.3 types, locked or not; none on ProDOS. */
    @Test
    fun entriesHaveTheirTypes() {
        val names = listOf("HELLO", "OIL BARON", "HAUNTED HOUSE", "ROBOTRON", "INSTRUCTIONS", "SHAPES", "SCORES")
        val types = listOf(0x02, 0x82, 0x01, 0x84, 0x00, 0x99, 0x08)
        val got = DiskDirectory.entries("x.dsk", dos33(names, types))!!
        assertEquals(names, got.map { it.name })
        assertEquals(listOf('A', 'A', 'I', 'B', 'T', null, 'S'), got.map { it.type })
        assertEquals(true, got.all { it.dos33 })
        val pro = DiskDirectory.entries("x.po", prodos(listOf("PRODOS", "GAME")))!!
        assertEquals(listOf(null, null), pro.map { it.type })
        assertEquals(false, pro.any { it.dos33 })
    }

    @Test
    fun suggestionsKnowTheirFiles() {
        assertEquals(listOf(ProgramSuggestion("Star Blazer", "STAR.BLAZER"), ProgramSuggestion("Sb", "SB.OBJ")),
            DiskDirectory.suggestionsFrom(listOf("DOS", "STAR.BLAZER", "SB.OBJ")))
    }
}
