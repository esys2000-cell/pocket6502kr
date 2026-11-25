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

    /** MACHINE offers the machines that take all its files. */
    @Test
    fun itsCandidatesAreTheMachinesThatTakeAllItsFiles() {
        val machine = CardMachine.of(listOf(FileMachine.NotLooked(mark, crt), FileMachine.NotLooked(mark, orbs)))
        assertEquals(orbs, machine.candidates)
        assertTrue(machine.canChoose)
        assertFalse("the Kit's alone: nothing to choose", CardMachine.of(listOf(FileMachine.Known(kit, Certainty.BY_EXTENSION, listOf(kit)))).canChoose)
    }

    @Test
    fun onlyAnUnknownCardHasNoGroup() {
        assertNull(CardMachine.Unknown(crt, crt, null).group)
        assertEquals(grand, CardMachine.Chosen(grand, orbs).group)
        assertEquals(grand, CardMachine.Named(grand, orbs).group)
    }

    /** The "MORE THAN ONE MACHINE" hint: only a card recognised by less than a signature, that could be another. */
    @Test
    fun itCouldDifferOnlyWhenRecognisedByLessThanASignature() {
        assertTrue(CardMachine.Recognized(mark, Certainty.BY_SHAPE, orbs).couldDiffer)
        assertFalse(CardMachine.Recognized(mark, Certainty.BY_SIGNATURE, orbs).couldDiffer)
        assertFalse("one machine takes it", CardMachine.Recognized(kit, Certainty.BY_EXTENSION, listOf(kit)).couldDiffer)
        assertFalse("the user's word", CardMachine.Chosen(grand, orbs).couldDiffer)
        assertFalse("the catalog's", CardMachine.Named(mark, orbs).couldDiffer)
        assertFalse("BOOT asks instead", CardMachine.Unknown(orbs, orbs, null).couldDiffer)
        assertFalse("looked at before the page shows", CardMachine.Assumed(mark, orbs).couldDiffer)
    }
}
