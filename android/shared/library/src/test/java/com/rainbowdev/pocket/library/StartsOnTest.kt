package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a game's page says it starts on ([StartsOn]): each line, and what its list's default comes to while it's in use. */
class StartsOnTest {
    private val orbs = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)

    private fun starts(
        catalog: OrbModel?,
        own: GameChoice<OrbModel> = GameChoice.Default,
        card: CardMachine = CardMachine.Named(OrbModel.MARK_GROUP, listOf(OrbModel.MARK_GROUP))
    ) = StartsOn(
        card = card,
        models = OrbModel.entries.filter { it.group == OrbModel.MARK_GROUP },
        model = own,
        catalogModel = catalog,
        startsOn = if (card is CardMachine.Unknown) null else (own as? GameChoice.Own)?.value ?: catalog ?: OrbModel.DEFAULT,
        roms = emptyList(), rom = GameChoice.Default, romNote = null, romFiles = { emptyList() }
    )

    @Test
    fun withNoCatalogModelTheDefaultIsSysAndItsListSaysTheModel() {
        val sys = starts(catalog = null)
        assertEquals("SYS", sys.modelDefault)
        assertEquals(OrbModel.DEFAULT.label, sys.modelDefaultIs)
    }

    @Test
    fun withACatalogModelTheDefaultIsAutoOnTheGamesModel() {
        val game = starts(catalog = OrbModel.MARK_III)
        assertEquals("AUTO", game.modelDefault)
        assertEquals(OrbModel.MARK_III.label, game.modelDefaultIs)
    }

    /** MACHINE opens its list only for files more than one machine takes; AUTO there says the machine, not why. */
    @Test
    fun machineIsAChoiceForFilesOfSeveralMachinesAndAutoSaysWhichMachine() {
        val recognised = starts(catalog = null, card = CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, orbs))
        assertTrue(recognised.canChooseMachine)
        assertEquals(orbs, recognised.machines)
        assertEquals(GameChoice.Default, recognised.machine)
        assertEquals("ORB MARK", recognised.machineAutoIs)
        assertEquals("ORB MARK", starts(catalog = null, card = CardMachine.Named(OrbModel.MARK_GROUP, orbs)).machineAutoIs)
    }

    /** A choice made on the page needs no words: the list marks it. */
    @Test
    fun aChoiceMadeOnThePageLeavesItsDefaultWithoutWords() {
        val chosen = starts(catalog = null, card = CardMachine.Chosen(OrbModel.GRAND_GROUP, orbs))
        assertEquals(GameChoice.Own(OrbModel.GRAND_GROUP), chosen.machine)
        assertNull("AUTO isn't in use", chosen.machineAutoIs)
        assertNull("SYS isn't in use", starts(catalog = OrbModel.MARK_III, own = GameChoice.Own(OrbModel.MARK_I)).modelDefaultIs)
    }

    /** Files only one machine takes: MACHINE is fixed on it. */
    @Test
    fun filesOfOneMachineFixMachineOnIt() {
        val one = starts(catalog = null)
        assertFalse("one machine takes them", one.canChooseMachine)
        assertFalse(one.canChoose(StartsOnPart.MACHINE))
        assertEquals(OrbModel.MARK_GROUP, one.machineNow)
    }

    /** Unknown: BOOT asks; MODEL and ROM are unknown with it, until it has a machine. */
    @Test
    fun anUnknownMachineLeavesModelAndRomUnknownAndAutoSaysBootAsks() {
        val unknown = starts(catalog = null, card = CardMachine.Unknown(orbs, orbs, likely = null))
        assertEquals("BOOT asks which", unknown.machineAutoIs)
        assertNull(unknown.machineNow)
        assertFalse(unknown.canChooseModel)
        assertEquals("UNKNOWN", unknown.fixedModel)
        assertEquals("UNKNOWN", unknown.fixedRom)
    }

    /** A machine of one model, with no ROM choices: both fixed, and neither line opens a list. */
    @Test
    fun aSingleModelAndItsOwnRomAreFixed() {
        val single = StartsOn(
            card = CardMachine.Named(OrbModel.GRAND_GROUP, listOf(OrbModel.GRAND_GROUP)),
            models = listOf(OrbModel.GRAND), model = GameChoice.Default, startsOn = OrbModel.GRAND,
            roms = emptyList(), rom = GameChoice.Default, romNote = null, romFiles = { emptyList() }
        )
        assertFalse(single.canChoose(StartsOnPart.MODEL))
        assertFalse(single.canChoose(StartsOnPart.ROM))
        assertEquals(OrbModel.GRAND.label, single.fixedModel)
        assertEquals("FIXED", single.fixedRom)
    }

    /** ROM's AUTO says which ROM it picks while it's in use, or that none of them is there. */
    @Test
    fun romsAutoSaysWhichRomOrThatNoneIsThere() {
        fun roms(note: RomNote?, rom: GameChoice<OrbRom> = GameChoice.Default) = StartsOn(
            card = CardMachine.Named(OrbModel.GRAND_GROUP, listOf(OrbModel.GRAND_GROUP)),
            models = listOf(OrbModel.GRAND), model = GameChoice.Default, startsOn = OrbModel.GRAND,
            roms = OrbRom.entries, rom = rom, romNote = note, romFiles = { emptyList() }
        )
        val first = OrbRom.entries.first()
        assertEquals(first.title, roms(RomNote.First(first)).romAutoIs)
        assertEquals("None in your ROM folder", roms(null).romAutoIs)
        assertNull("a ROM chosen on the page", roms(RomNote.Chosen(first, missing = false), GameChoice.Own(first)).romAutoIs)
    }
}
