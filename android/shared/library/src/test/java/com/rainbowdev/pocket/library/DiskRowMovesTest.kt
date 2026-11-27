package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.library.DiskButton.Boot
import com.rainbowdev.pocket.library.DiskButton.Drive
import com.rainbowdev.pocket.library.DiskButton.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiskRowMovesTest {
    private val floppy = DiskButton.of(bootable = true, drives = listOf(D1, D2), present = true)
    private val hardDisk = DiskButton.of(bootable = true, drives = listOf(HD), present = true)
    private val foundElsewhere = DiskButton.of(bootable = false, drives = listOf(D1, D2), present = false)
    private val nowhere = DiskButton.of(bootable = false, drives = emptyList(), present = false)
    private val tape = DiskButton.of(bootable = false, drives = listOf(OrbSlots.TAPE.id), present = true)

    @Test
    fun aRowShowsBootItsDrivesThenMove() {
        assertEquals("left to right, as the row draws them", listOf(Boot, Drive(D1), Drive(D2), Move), floppy)
        assertEquals("a missing disk found elsewhere: only its drives", listOf(Drive(D1), Drive(D2)), foundElsewhere)
        assertEquals("a missing disk nowhere to be found: nothing to press", emptyList<DiskButton>(), nowhere)
    }

    @Test
    fun downKeepsTheSameButtonWhenTheRowBelowHasIt() {
        val moves = DiskRowMoves(listOf(floppy, floppy))
        assertEquals(DiskRowMove(1, Drive(D2)), moves.below(0, Drive(D2)))
        assertEquals(DiskRowMove(1, Move), moves.below(0, Move))
    }

    @Test
    fun upKeepsTheSameButtonWhenTheRowAboveHasIt() {
        val moves = DiskRowMoves(listOf(floppy, foundElsewhere))
        assertEquals("D1 stays on D1 though the row above has more buttons", DiskRowMove(0, Drive(D1)), moves.above(1, Drive(D1)))
    }

    @Test
    fun aRowWithoutTheButtonTakesItsFirst() {
        val moves = DiskRowMoves(listOf(floppy, hardDisk, foundElsewhere, tape))
        assertEquals("the hard disk's row has no D1: its BOOT", DiskRowMove(1, Boot), moves.below(0, Drive(D1)))
        assertEquals("no MOVE TO TITLE on a missing disk: its first drive", DiskRowMove(2, Drive(D1)), moves.below(1, Move))
        assertEquals("a tape's row has only its tape button", DiskRowMove(3, Drive(OrbSlots.TAPE.id)), moves.below(2, Drive(D2)))
    }

    @Test
    fun aRowWithNothingToPressIsPassedOver() {
        val moves = DiskRowMoves(listOf(floppy, nowhere, floppy))
        assertEquals(DiskRowMove(2, Drive(D2)), moves.below(0, Drive(D2)))
        assertEquals(DiskRowMove(0, Drive(D2)), moves.above(2, Drive(D2)))
    }

    @Test
    fun offTheFirstOrLastRowTheFocusLeavesTheRows() {
        val moves = DiskRowMoves(listOf(floppy, floppy, nowhere))
        assertNull("above the first row: the page's actions or the release's BOOT", moves.above(0, Boot))
        assertNull("below the last row with buttons: past the release", moves.below(1, Boot))
    }
}
