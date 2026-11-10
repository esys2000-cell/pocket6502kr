package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FakeEngine
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.KitVideoMode
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbVideoMode
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.settings.FamilySettings
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintCatalog
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.KIT_GAMES
import com.rainbowdev.pocket.library.KIT_READERS
import com.rainbowdev.pocket.library.KitPrograms
import com.rainbowdev.pocket.library.ORB_GAMES
import com.rainbowdev.pocket.library.ORB_READERS
import com.rainbowdev.pocket.library.OrbPrograms
import com.rainbowdev.pocket.library.ProgramReaders
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.words.BuiltInWordList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Orb and the Kit in one app ([AppMachines]): every family's parts, each model's own. */
class AppMachinesTest {
    private var kitEngines = 0

    private fun family(
        id: String,
        models: ModelCatalog,
        slots: List<MediaSlot>,
        settings: FamilySettings,
        games: GameRules,
        programs: ProgramReaders,
        wordLists: List<BuiltInWordList>,
        createEngine: () -> FakeEngine = { FakeEngine() }
    ) = MachineFamily(
        id = id, models = models, slots = slots, createEngine = createEngine, settings = settings,
        startFrame = FrameSize(320, 200), roms = RomCatalog(emptyList()), saveUpgrades = emptyList(), games = games,
        programs = programs, wordLists = wordLists,
        hints = FamilyHints(HintCatalog.FAMILY_WRITTEN.associateWith { "$id: ${it.key}" }, emptyList(), seenTag = id),
        librarySnapshotUpgrades = emptyList(),
        createOwners = { error("not built in these tests") }
    )

    private val orb = family(
        "orb", OrbModel.CATALOG, OrbSlots.ALL, FamilySettings("orb_model"),
        ORB_GAMES, ORB_READERS, listOf(BuiltInWordList("orb_basic", "ORB BASIC", commands = true))
    )
    private fun kit(
        slots: List<MediaSlot> = KitSlots.ALL,
        wordLists: List<BuiltInWordList> = listOf(BuiltInWordList("kit_basic", "KIT BASIC", commands = true))
    ) = family(
        "kit", KitModel.CATALOG, slots, FamilySettings("kit_model"),
        KIT_GAMES, KIT_READERS, wordLists, createEngine = { kitEngines++; FakeEngine() }
    )

    private val machines = AppMachines(listOf(orb, kit()))

    @Test
    fun theDefaultVideoModeIsTheFirstFamilysThatHasModes() {
        assertEquals(OrbVideoMode.SHARP, machines.models.defaultVideoMode)
        val grandOnly = family(
            "orb", ModelCatalog(listOf(OrbModel.GRAND), OrbModel.GRAND, "orb-custom-profile", defaultVideoMode = null),
            OrbSlots.ALL, FamilySettings("orb_model"), ORB_GAMES, ORB_READERS, emptyList()
        )
        assertEquals(KitVideoMode.LCD, AppMachines(listOf(grandOnly, kit())).models.defaultVideoMode)
    }

    @Test
    fun theModelsAreEveryFamilysWithTheFirstsAsTheApps() {
        assertEquals(OrbModel.entries + KitModel.entries, machines.models.all)
        assertEquals(OrbModel.DEFAULT, machines.models.default)
        assertEquals(OrbModel.CATALOG.keyboards.profileFormat, machines.models.keyboards.profileFormat)
        assertEquals("orb_model", machines.settings.modelKey)
        assertSame(orb, machines.familyOf(OrbModel.GRAND))
        assertEquals("kit", machines.familyOf(KitModel.ONE).id)
    }

    @Test
    fun theDrivesReadersWordListsAndGamesAreEveryFamilys() {
        assertEquals(OrbSlots.ALL + KitSlots.ALL, machines.slots)
        assertSame(OrbPrograms, machines.programs.forDisk("Lode.dsk"))
        assertSame(KitPrograms, machines.programs.forDisk("Blocks.kit"))
        assertEquals(listOf("orb_basic", "kit_basic"), machines.wordLists.map { it.key })
        assertEquals(KitModel.GROUP, machines.games.gamesGroupFor("Blocks.kit"))
    }

    /** A family's engine is made only when one of its models is first asked about. */
    @Test
    fun aFamilysEngineIsMadeWhenItsModelIsFirstNeeded() {
        val engine = machines.createEngine()
        assertEquals(0, kitEngines)
        engine.speedLimits(OrbModel.MARK_II)
        assertEquals(0, kitEngines)
        engine.speedLimits(KitModel.ONE)
        engine.speedLimits(KitModel.ONE)
        assertEquals(1, kitEngines)
    }

    @Test
    fun aFamilysStartStepsAreForItsModelsAlone() {
        val everyModel = object : GameSlotStep {
            override fun appliesTo(model: MachineModel) = true
            override suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?) = StartStep.Prepared(familyStart)
            override fun gameSlot(model: MachineModel) = SlotId(1)
        }
        val scoped = everyModel.onlyOn(OrbModel.CATALOG)
        assertTrue(scoped.appliesTo(OrbModel.MARK_II))
        assertFalse(scoped.appliesTo(KitModel.ONE))
        assertEquals(SlotId(1), (scoped as GameSlotStep).gameSlot(OrbModel.MARK_II))
    }

    @Test
    fun whatTwoFamiliesWouldBothClaimIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { AppMachines(listOf(orb, kit(slots = listOf(OrbSlots.D2)))) }
        assertThrows(IllegalArgumentException::class.java) { AppMachines(listOf(orb, kit(wordLists = orb.wordLists))) }
        assertThrows(IllegalArgumentException::class.java) { AppMachines(listOf(orb, orb)) }
        assertThrows(IllegalArgumentException::class.java) { AppMachines(emptyList()) }
    }
}
