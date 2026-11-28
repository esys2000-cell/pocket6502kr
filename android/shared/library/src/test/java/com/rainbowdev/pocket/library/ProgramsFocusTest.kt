package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.library.ProgramsFocus.ProgramButton
import com.rainbowdev.pocket.library.ProgramsFocus.Spot
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgramsFocusTest {
    @Test
    fun addingAFileLandsOnTheFileThatTookItsPlace() {
        val spots = ProgramsFocus.afterAdd(listOf("A", "B", "C"), "B", listOf("A", "C"), programs = 3)
        assertEquals(Spot.DiskFile("C"), spots.first())
    }

    @Test
    fun addingTheLastFileLandsOnTheOneBefore() {
        val spots = ProgramsFocus.afterAdd(listOf("A", "B"), "B", listOf("A"), programs = 2)
        assertEquals(Spot.DiskFile("A"), spots.first())
    }

    @Test
    fun addingTheOnlyFileLandsOnTheProgramItBecame() {
        val spots = ProgramsFocus.afterAdd(listOf("HELLO"), "HELLO", emptyList(), programs = 4)
        assertEquals("the left pane is empty: the new program, last on the card, its file icon else its name",
            listOf(Spot.Program(3, ProgramButton.FILE), Spot.Program(3, ProgramButton.NAME)), spots)
    }

    @Test
    fun removingAProgramLandsOnTheRemoveOfTheOneThatTookItsPlace() {
        assertEquals(Spot.Program(1, ProgramButton.REMOVE), ProgramsFocus.afterRemove(1, programs = 3).first())
        assertEquals("the last removed: the one before", Spot.Program(1, ProgramButton.REMOVE), ProgramsFocus.afterRemove(2, programs = 2).first())
        assertEquals("none left: the add box", listOf(Spot.AddBox), ProgramsFocus.afterRemove(0, programs = 0))
    }

    @Test
    fun movingAProgramFollowsItThenTheOtherButtonAtAnEnd() {
        assertEquals(listOf(Spot.Program(0, ProgramButton.UP), Spot.Program(0, ProgramButton.DOWN)), ProgramsFocus.afterMove(0, up = true))
        assertEquals(Spot.Program(4, ProgramButton.DOWN), ProgramsFocus.afterMove(4, up = false).first())
    }
}
