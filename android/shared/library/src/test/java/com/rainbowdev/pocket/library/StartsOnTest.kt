package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a game's page says it starts on ([StartsOn]): SYS, or AUTO when its catalog names its model. */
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
    fun withNoCatalogModelTheDefaultIsSys() {
        val sys = starts(catalog = null)
        assertEquals("SYS", sys.modelDefault)
        assertEquals("Starts on the ${OrbModel.DEFAULT.label}, the model chosen in SYS → MODEL", sys.modelCaption)
    }

    @Test
    fun withACatalogModelTheDefaultIsTheGamesAndSaysWhy() {
        val game = starts(catalog = OrbModel.MARK_III)
        assertEquals("AUTO", game.modelDefault)
        assertEquals("AUTO starts it on the ${OrbModel.MARK_III.label}, which every version of this game runs on", game.modelCaption)
    }

    /** MACHINE shows only for files more than one machine takes, AUTO unless the user chose. */
    @Test
    fun machineShowsForFilesOfSeveralMachinesAndSaysWhatAutoIs() {
        assertFalse("one machine takes them", starts(catalog = null).hasMachines)
        val recognised = starts(catalog = null, card = CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, orbs))
        assertTrue(recognised.hasMachines)
        assertEquals(orbs, recognised.machines)
        assertEquals(GameChoice.Default, recognised.machine)
        assertEquals("AUTO starts it on the ORB MARK, as its files say", recognised.machineCaption)
        assertEquals("AUTO starts it on the ORB MARK, which its catalog names",
            starts(catalog = null, card = CardMachine.Named(OrbModel.MARK_GROUP, orbs)).machineCaption)
    }

    @Test
    fun aChosenMachineIsTheDrumsAndNeedsNoWords() {
        val chosen = starts(catalog = null, card = CardMachine.Chosen(OrbModel.GRAND_GROUP, orbs))
        assertEquals(GameChoice.Own(OrbModel.GRAND_GROUP), chosen.machine)
        assertNull(chosen.machineCaption)
    }

    /** Unknown: BOOT asks; there's no model to show or choose until it has a machine. */
    @Test
    fun anUnknownMachineHasNoModelAndSaysBootAsks() {
        val unknown = starts(catalog = null, card = CardMachine.Unknown(orbs, orbs, likely = null))
        assertEquals("Its files fit more than one machine, so BOOT asks which", unknown.machineCaption)
        assertFalse(unknown.hasModels)
        assertNull(unknown.modelCaption)
    }

    @Test
    fun aChosenModelNeedsNoWords() {
        assertNull(starts(catalog = OrbModel.MARK_III, own = GameChoice.Own(OrbModel.MARK_I)).modelCaption)
    }
}
