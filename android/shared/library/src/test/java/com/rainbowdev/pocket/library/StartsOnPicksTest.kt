package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a card keeps when BOOT STARTS IT ON changes ([StartsOnPicks]), in the edits' format of before. */
class StartsOnPicksTest {
    private val orbs = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)

    private fun game(machine: CardMachine) = LibraryGame(
        id = "g", title = "Game", subtitle = null, tags = emptyList(),
        disks = listOf(LibraryDisk("game.dsk", null, null, boot = true, present = true)),
        contains = emptyList(), machine = machine, inCatalog = false,
        bootDisk = "game.dsk", bootSure = true, missingBootLabel = null, bootKind = null
    )

    private val markGame = game(CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, orbs))
    private val twoFamilies = game(CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, listOf(OrbModel.MARK_GROUP, KitModel.GROUP)))

    private fun CardChange?.on(choices: CardChoices = CardChoices()) = this?.invoke(choices)

    /** The Grand picked for a Mark game its drives take: kept with its group, as a IIgs for an Apple II game. */
    @Test
    fun aModelIsKeptWithItsGroup() {
        assertEquals(CardChoices(model = OrbModel.GRAND.storedId, machine = OrbModel.GRAND_GROUP.id),
            StartsOnPicks.model(markGame, GameChoice.Own(OrbModel.GRAND)).on())
    }

    @Test
    fun aModelWhoseDrivesDontTakeTheGameIsRefused() {
        val marksOnly = game(CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, listOf(OrbModel.MARK_GROUP)))
        assertNull(StartsOnPicks.model(marksOnly, GameChoice.Own(OrbModel.GRAND)))
    }

    /** AUTO forgets the model and its group: the card's files say the machine again. */
    @Test
    fun autoForgetsTheModelAndItsGroup() {
        val picked = CardChoices(model = OrbModel.GRAND.storedId, machine = OrbModel.GRAND_GROUP.id, name = "Kept")
        assertEquals(CardChoices(name = "Kept"), StartsOnPicks.model(markGame, GameChoice.Default).on(picked))
    }

    /** For files of two families, AUTO keeps the family that was told: the model goes, the family stays. */
    @Test
    fun autoKeepsAFamilyTheFilesNeededTelling() {
        val toldKit = game(CardMachine.Chosen(KitModel.GROUP, listOf(OrbModel.MARK_GROUP, KitModel.GROUP)))
        assertEquals(CardChoices(machine = KitModel.GROUP.id),
            StartsOnPicks.model(toldKit, GameChoice.Default).on(CardChoices(machine = KitModel.GROUP.id, model = 9)))
    }

    @Test
    fun aFamilyIsKeptByItsGroupAndClearsTheModelAndRom() {
        assertEquals(CardChoices(machine = KitModel.GROUP.id),
            StartsOnPicks.family(twoFamilies, GameChoice.Own(KitModel.FAMILY)).on(CardChoices(model = 1, rom = "A")))
        assertEquals(CardChoices(), StartsOnPicks.family(twoFamilies, GameChoice.Default).on(CardChoices(machine = KitModel.GROUP.id)))
        assertNull("files of one family have no FAMILY to choose", StartsOnPicks.family(markGame, GameChoice.Own(OrbModel.FAMILY)))
    }

    /** A ROM of any model the game can start on: the Grand's, for a Mark game the Grand takes. */
    @Test
    fun aRomOfAModelTheGameCanStartOnIsKept() {
        assertEquals(CardChoices(rom = OrbRom.ROM_A.label), StartsOnPicks.rom(markGame, GameChoice.Own(OrbRom.ROM_A), TEST_ROM_CHOICES).on())
        val marksOnly = game(CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, listOf(OrbModel.MARK_GROUP)))
        assertNull("no model it starts on has ROMs to choose", StartsOnPicks.rom(marksOnly, GameChoice.Own(OrbRom.ROM_A), TEST_ROM_CHOICES))
    }
}
