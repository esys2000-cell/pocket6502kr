package com.pocket6502.apple.disk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwoImgHeaderTest {

    /** A 64-byte header: [magic], ProDOS order, data at 64, [length] bytes long. */
    private fun header(magic: String = "2IMG", length: Int = 819_200): ByteArray {
        val h = ByteArray(TwoImgHeader.SIZE)
        magic.toByteArray(Charsets.US_ASCII).copyInto(h)
        fun le32(o: Int, v: Int) { for (i in 0..3) h[o + i] = (v ushr (8 * i)).toByte() }
        le32(12, TwoImgHeader.PRODOS_ORDER)
        le32(24, TwoImgHeader.SIZE)
        le32(28, length)
        return h
    }

    @Test
    fun aHeaderSaysWhereTheDiskIs() {
        val h = TwoImgHeader.parse(header())
        assertNotNull(h)
        assertTrue(h!!.prodosOrder)
        assertEquals(TwoImgHeader.SIZE, h.offset)
        assertEquals(819_200, h.length)
    }

    /** DOTW and GSInvaders on Asimov (2026-11). */
    @Test
    fun aBackwardsHeaderIsNoHeaderButIsFound() {
        val start = header("GMI2").copyOf(TwoImgHeader.MAGIC_SIZE)
        assertNull(TwoImgHeader.parse(header("GMI2")))
        assertTrue(TwoImgHeader.isBackwards("DOTW.2mg", start))
        assertTrue(TwoImgHeader.isBackwards("GSInvaders.2IMG", start))
    }

    /** So a fixed copy clears the warning: the file is what's checked. */
    @Test
    fun aRightHeaderOrAnotherKindOfDiskIsNotBackwards() {
        assertFalse(TwoImgHeader.isBackwards("Fixed.2mg", header().copyOf(TwoImgHeader.MAGIC_SIZE)))
        // Only a .2mg has the header: another disk may start with anything.
        assertFalse(TwoImgHeader.isBackwards("Odd.po", header("GMI2")))
        assertFalse(TwoImgHeader.isBackwards("Short.2mg", byteArrayOf(0x47, 0x4D)))
    }
}
