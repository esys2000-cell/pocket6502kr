package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A card's machine from its files' ([CardMachine.of]), and what its page offers for it. */
class CardMachineTest {
    private val mark = OrbModel.MARK_GROUP
    private val grand = OrbModel.GRAND_GROUP
    private val kit = KitModel.GROUP
    private val orbs = listOf(mark, grand)
    private val crt = listOf(mark, grand, kit)

    @Test
    fun theSurestOfItsFilesWinsTheFirstOnATie() {
        val machine = CardMachine.of(listOf(
            FileMachine.Known(mark, Certainty.BY_SHAPE, orbs),
            FileMachine.Known(grand, Certainty.BY_SIGNATURE, orbs),
            FileMachine.Known(mark, Certainty.BY_SIGNATURE, orbs)
        ))
        assertEquals(CardMachine.Recognized(grand, Certainty.BY_SIGNATURE, orbs), machine)
    }

    @Test
    fun anUnknownFileMakesItUnknownUnlessAnotherIsKnown() {
        val unknown = FileMachine.Unknown(crt, tied = listOf(mark, kit), likely = kit)
        assertEquals("BOOT asks between the tied ones", CardMachine.Unknown(crt, listOf(mark, kit), kit), CardMachine.of(listOf(unknown)))
        assertEquals(
            "a sibling disk recognised settles it",
            CardMachine.Recognized(mark, Certainty.BY_SHAPE, orbs),
            CardMachine.of(listOf(unknown, FileMachine.Known(mark, Certainty.BY_SHAPE, crt), FileMachine.NotLooked(mark, orbs)))
        )
    }

    @Test
    fun filesNotLookedAtAreAssumedTheFirstFamilys() {
        assertEquals(CardMachine.Assumed(mark, orbs), CardMachine.of(listOf(FileMachine.NotLooked(mark, orbs))))
    }

    /** Its candidates are the machines that take all its files; FAMILY offers their families, MODEL their models. */
    @Test
    fun itsCandidatesAreTheMachinesThatTakeAllItsFiles() {
        val machine = CardMachine.of(listOf(FileMachine.NotLooked(mark, crt), FileMachine.NotLooked(mark, orbs)))
        assertEquals(orbs, machine.candidates)
        assertEquals("the Mark and the Grand are one family", listOf(OrbModel.FAMILY), machine.families)
        assertEquals("a Mark game can start on the Grand too", listOf(mark, OrbModel.GRAND_GROUP), machine.groupsWith(mark))
        val both = CardMachine.of(listOf(FileMachine.NotLooked(mark, listOf(mark, kit))))
        assertEquals("files the Kit takes too: two families", listOf(OrbModel.FAMILY, KitModel.FAMILY), both.families)
        assertEquals("but a Mark game starts only on its own family's", listOf(mark), both.groupsWith(mark))
    }

    /** AUTO starts a game only where its software runs: a Mark game on the Grand, never a Grand game on a Mark. */
    @Test
    fun autoStartsAGameOnlyWhereItsSoftwareRuns() {
        val machine = CardMachine.of(listOf(FileMachine.NotLooked(mark, orbs)))
        assertEquals(listOf(mark, OrbModel.GRAND_GROUP), machine.autoGroupsWith(mark))
        assertEquals(listOf(OrbModel.GRAND_GROUP), machine.autoGroupsWith(OrbModel.GRAND_GROUP))
        assertEquals("MODEL still offers the Marks for a Grand game", listOf(OrbModel.GRAND_GROUP, mark), machine.groupsWith(OrbModel.GRAND_GROUP))
    }

    @Test
    fun onlyAnUnknownCardHasNoGroup() {
        assertNull(CardMachine.Unknown(crt, crt, null).group)
        assertEquals(grand, CardMachine.Chosen(grand, orbs, auto = CardMachine.Named(mark, orbs)).group)
        assertEquals(grand, CardMachine.Named(grand, orbs).group)
    }
}
