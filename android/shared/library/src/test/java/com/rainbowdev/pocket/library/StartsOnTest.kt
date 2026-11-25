package com.rainbowdev.pocket.library

import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.OrbRom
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

    /** MACHINE turns only for files more than one machine takes, AUTO unless the user chose. */
    @Test
    fun machineTurnsForFilesOfSeveralMachinesAndSaysWhatAutoIs() {
        val recognised = starts(catalog = null, card = CardMachine.Recognized(OrbModel.MARK_GROUP, Certainty.BY_SHAPE, orbs))
        assertTrue(recognised.canChooseMachine)
        assertEquals(orbs, recognised.machines)
        assertEquals(GameChoice.Default, recognised.machine)
        assertEquals("AUTO starts it on the ORB MARK, as its files say", recognised.machineCaption)
        assertEquals("AUTO starts it on the ORB MARK, the machine this game is for",
            starts(catalog = null, card = CardMachine.Named(OrbModel.MARK_GROUP, orbs)).machineCaption)
    }

    @Test
    fun aChosenMachineIsTheDrumsAndSaysSo() {
        val chosen = starts(catalog = null, card = CardMachine.Chosen(OrbModel.GRAND_GROUP, orbs))
        assertEquals(GameChoice.Own(OrbModel.GRAND_GROUP), chosen.machine)
        assertEquals("Your pick for this game", chosen.machineCaption)
    }

    /** Files only one machine takes: MACHINE is fixed on it, with no AUTO to explain. */
    @Test
    fun filesOfOneMachineFixMachineOnIt() {
        val one = starts(catalog = null)
        assertFalse("one machine takes them", one.canChooseMachine)
        assertEquals(OrbModel.MARK_GROUP, one.machineNow)
        assertEquals("no AUTO to explain", "The only machine its files are for", one.machineCaption)
    }

    /** Unknown: BOOT asks; MODEL and ROM are unknown with it, until it has a machine. */
    @Test
    fun anUnknownMachineLeavesModelAndRomUnknownAndSaysBootAsks() {
        val unknown = starts(catalog = null, card = CardMachine.Unknown(orbs, orbs, likely = null))
        assertEquals("Its files fit more than one machine, so BOOT asks which", unknown.machineCaption)
        assertNull(unknown.machineNow)
        assertFalse(unknown.canChooseModel)
        assertEquals("UNKNOWN", unknown.fixedModel)
        assertEquals("UNKNOWN", unknown.fixedRom)
        assertEquals("Comes with the machine, once it's known", unknown.modelCaption)
        assertEquals("Comes with the machine, once it's known", unknown.romCaption)
    }

    /** A machine of one model, with no ROM choices: both fixed, said plainly, with no SYS or AUTO caption. */
    @Test
    fun aSingleModelAndItsOwnRomAreFixed() {
        val single = StartsOn(
            card = CardMachine.Named(OrbModel.GRAND_GROUP, listOf(OrbModel.GRAND_GROUP)),
            models = listOf(OrbModel.GRAND), model = GameChoice.Default, startsOn = OrbModel.GRAND,
            roms = emptyList(), rom = GameChoice.Default, romNote = null, romFiles = { emptyList() }
        )
        assertFalse(single.canChooseModel)
        assertFalse(single.canChooseRom)
        assertFalse("nothing to choose, so the box doesn't open", single.canChooseAny)
        assertEquals(OrbModel.GRAND.label, single.fixedModel)
        assertEquals("SYS → MODEL has no say in a one-model machine", "The ORB GRAND has one model", single.modelCaption)
        assertEquals("FIXED", single.fixedRom)
        assertEquals("Comes with the model", single.romCaption)
    }

    @Test
    fun aChosenModelSaysSo() {
        assertEquals("Your pick for this game", starts(catalog = OrbModel.MARK_III, own = GameChoice.Own(OrbModel.MARK_I)).modelCaption)
    }

    /** The drums keep one width: each is sized for every name it could show, any game's, and its fixed words. */
    @Test
    fun eachDrumIsSizedForEveryNameInTheApp() {
        val names = DrumNames.of(OrbModel.CATALOG, TEST_ROM_CHOICES)
        assertTrue(names.machines.containsAll(listOf("AUTO", "UNKNOWN", OrbModel.MARK_GROUP.tag, OrbModel.GRAND_GROUP.tag)))
        assertTrue(names.models.containsAll(listOf("AUTO", "SYS", "UNKNOWN") + OrbModel.entries.map { it.label }))
        assertTrue("the Grand's ROMs, though a Mark game has none",
            names.roms.containsAll(listOf("AUTO", "FIXED", "UNKNOWN") + OrbRom.entries.map { it.label }))
    }
}
