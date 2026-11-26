package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.RomChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What ▶ BOOT starts a game on, as its page and BOOT STARTS IT ON show it
 * ([StartsOn]): the line's words, each row's AUTO and fixed values.
 */
class StartsOnTest {
    private val marks = OrbModel.entries.filter { it.group == OrbModel.MARK_GROUP }
    private val orbs = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)

    private fun starts(
        card: CardMachine = CardMachine.Named(OrbModel.MARK_GROUP, orbs),
        models: List<MachineModel> = marks + OrbModel.GRAND,
        model: GameChoice<MachineModel> = GameChoice.Default,
        on: MachineModel? = OrbModel.DEFAULT,
        auto: MachineModel? = OrbModel.DEFAULT,
        roms: List<RomChoice> = emptyList(),
        rom: GameChoice<RomChoice> = GameChoice.Default,
        note: RomNote? = null,
        autoRom: RomChoice? = null
    ) = StartsOn(card, models, model, on, auto, roms, rom, note, autoRom, romFiles = { emptyList() })

    /** The line says the model by its full name; AUTO's pill always says what AUTO comes to, lit or not. */
    @Test
    fun theLineNamesTheModelAndAutosPillNeverChanges() {
        val auto = starts()
        assertEquals(OrbModel.DEFAULT.fullName, auto.summary)
        assertEquals("AUTO · ${OrbModel.DEFAULT.label}", auto.modelAuto)
        val picked = starts(model = GameChoice.Own(OrbModel.GRAND), on = OrbModel.GRAND)
        assertEquals(OrbModel.GRAND.fullName, picked.summary)
        assertEquals("another pill lit: AUTO's words stay", "AUTO · ${OrbModel.DEFAULT.label}", picked.modelAuto)
    }

    /** MODEL offers the family's models whose drives take the disks, the Grand among the Marks. */
    @Test
    fun modelOffersEveryModelWhoseDrivesTakeTheGame() {
        val both = starts()
        assertTrue(both.canChooseModel)
        assertEquals(marks + OrbModel.GRAND, both.models)
        assertFalse("one family: FAMILY is fixed", both.canChooseFamily)
        assertEquals(OrbModel.FAMILY.title, both.fixedFamily)
    }

    /** A ROM chosen for the model shows on the line; one chosen for another model of the card doesn't. */
    @Test
    fun aRomChosenForTheModelShowsOnTheLine() {
        val grand = starts(model = GameChoice.Own(OrbModel.GRAND), on = OrbModel.GRAND, roms = OrbRom.entries,
            rom = GameChoice.Own(OrbRom.ROM_A), note = RomNote.Chosen(OrbRom.ROM_A, missing = false))
        assertEquals("${OrbModel.GRAND.fullName} · ROM A", grand.summary)
        val onAMark = starts(rom = GameChoice.Own(OrbRom.ROM_A))
        assertEquals("the Grand's ROM says nothing on a Mark", OrbModel.DEFAULT.fullName, onAMark.summary)
        assertFalse("a Mark has no ROM choices", onAMark.canChooseRom)
        assertEquals("FIXED", onAMark.fixedRom)
    }

    @Test
    fun romsAutoSaysWhichRomOrThatNoneIsThere() {
        val grand = starts(on = OrbModel.GRAND, roms = OrbRom.entries, note = RomNote.Chosen(OrbRom.ROM_A, missing = false),
            rom = GameChoice.Own(OrbRom.ROM_A), autoRom = OrbRom.ROM_B)
        assertEquals("AUTO's, whichever is lit", "AUTO · B", grand.romAuto)
        assertEquals("AUTO · NONE THERE", starts(on = OrbModel.GRAND, roms = OrbRom.entries).romAuto)
    }

    /** Files two families take: FAMILY has a choice, and a family chosen shows as its own pick. */
    @Test
    fun familyIsAChoiceOnlyForFilesOfTwoFamilies() {
        val two = listOf(OrbModel.MARK_GROUP, KitModel.GROUP)
        val auto = starts(card = CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, two))
        assertTrue(auto.canChooseFamily)
        assertEquals(GameChoice.Default, auto.family)
        assertEquals("AUTO · ${OrbModel.FAMILY.title}", auto.familyAuto)
        val chosen = starts(card = CardMachine.Chosen(KitModel.GROUP, two, auto = CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, two)),
            models = KitModel.entries, on = KitModel.entries.first())
        assertEquals(GameChoice.Own(KitModel.FAMILY), chosen.family)
        assertEquals("AUTO still says what the files say", "AUTO · ${OrbModel.FAMILY.title}", chosen.familyAuto)
    }

    /** Unknown: BOOT asks; the line says so and the rows are unknown until it has a machine. */
    @Test
    fun anUnknownMachineSaysBootAsks() {
        val unknown = starts(card = CardMachine.Unknown(listOf(OrbModel.MARK_GROUP, KitModel.GROUP), emptyList(), likely = null),
            models = emptyList(), on = null, auto = null)
        assertEquals("asks which machine", unknown.summary)
        assertEquals("AUTO · UNKNOWN", unknown.familyAuto)
        assertFalse(unknown.canChooseModel)
        assertEquals("UNKNOWN", unknown.fixedModel)
        assertEquals("UNKNOWN", unknown.fixedRom)
    }

    /** A game only one model's drives take, with no ROM choices: nothing to choose, so the line doesn't open. */
    @Test
    fun aGameOnlyOneModelTakesHasNothingToChoose() {
        val one = starts(card = CardMachine.Named(OrbModel.GRAND_GROUP, listOf(OrbModel.GRAND_GROUP)), models = listOf(OrbModel.GRAND),
            on = OrbModel.GRAND)
        assertFalse(one.canChooseAny)
        assertEquals(OrbModel.GRAND.label, one.fixedModel)
    }
}
