package com.rainbowdev.pocket.atari

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where ANTIC draws text, followed through its display list ([AtariDisplayList]). */
class AtariDisplayListTest {
    private val memory = AtariMemory()
    private val screen = 0x9C40

    @Test
    fun theOssScreenIs24LinesUnder24BlankScanlines() {
        memory.showing(AtariMemory.graphics0(screen))
        val block = checkNotNull(AtariDisplayList.textBlock(memory))
        assertEquals(24, block.topScanline)
        assertEquals((0 until 24).map { screen + 40 * it }, block.rows)
    }

    @Test
    fun aMixedModeScreensTextWindowIsRead() {
        // GRAPHICS 3: 20 lines of mode 8 (8 scanlines each), then 4 text lines from their own address.
        val list = listOf(0x70, 0x70, 0x70, 0x48, 0x00, 0x90) + List(19) { 0x08 } + listOf(0x42, 0x60, 0x9F, 0x02, 0x02, 0x02, 0x41, 0x20, 0x9C)
        memory.showing(list)
        val block = checkNotNull(AtariDisplayList.textBlock(memory))
        assertEquals("under the picture's 160 scanlines", 24 + 160, block.topScanline)
        assertEquals(listOf(0x9F60, 0x9F88, 0x9FB0, 0x9FD8), block.rows)
    }

    @Test
    fun theScreenCounterWrapsWithinItsFourKilobytes() {
        memory.showing(listOf(0x70, 0x42, 0xE8, 0x0F, 0x02, 0x41, 0x20, 0x9C))
        assertEquals(listOf(0x0FE8, 0x0010), checkNotNull(AtariDisplayList.textBlock(memory)).rows)
    }

    @Test
    fun whatCantBeReadExactlyIsNotRead() {
        memory.showing(listOf(0x70, 0x42, 0x40, 0x9C, 0x70, 0x02, 0x41, 0x20, 0x9C))
        assertNull("two blocks of text", AtariDisplayList.textBlock(memory))
        memory.showing(listOf(0x70, 0x52, 0x40, 0x9C, 0x41, 0x20, 0x9C))
        assertNull("fine scrolled", AtariDisplayList.textBlock(memory))
        memory.showing(AtariMemory.graphics0(screen), chbase = 0x40)
        assertNull("a game's own font", AtariDisplayList.textBlock(memory))
        memory.showing(AtariMemory.graphics0(screen))
        memory.antic[0x0] = 0x21
        assertNull("a narrow playfield", AtariDisplayList.textBlock(memory))
        memory.antic[0x0] = 0x02
        assertNull("no display list", AtariDisplayList.textBlock(memory))
        memory.showing(listOf(0x01, 0x20, 0x9C))
        assertNull("a list that only jumps to itself", AtariDisplayList.textBlock(memory))
    }
}
