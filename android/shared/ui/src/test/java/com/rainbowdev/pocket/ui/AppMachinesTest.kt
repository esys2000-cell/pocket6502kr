package com.rainbowdev.pocket.ui

import com.rainbowdev.pocket.core.FakeEngine
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.FrameSize
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.KeyFront
import com.rainbowdev.pocket.core.KeyFronts
import com.rainbowdev.pocket.core.KitKeyboard
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.KitVideoMode
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbVideoMode
import com.rainbowdev.pocket.core.PowerOnFronts
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.VideoModes
import com.rainbowdev.pocket.design.hints.FamilyHints
import com.rainbowdev.pocket.design.hints.HintCatalog
import com.rainbowdev.pocket.family.FamilyLibrary
import com.rainbowdev.pocket.family.FamilyMachines
import com.rainbowdev.pocket.family.MachineFamily
import com.rainbowdev.pocket.library.GameRules
import com.rainbowdev.pocket.library.KIT_GAMES
import com.rainbowdev.pocket.library.KIT_READERS
import com.rainbowdev.pocket.library.KitPrograms
import com.rainbowdev.pocket.library.ORB_GAMES
import com.rainbowdev.pocket.library.ORB_READERS
import com.rainbowdev.pocket.library.OrbPrograms
import com.rainbowdev.pocket.library.ProgramReader
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.words.BuiltInWordList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        games: GameRules,
        programs: List<ProgramReader>,
        wordLists: List<BuiltInWordList>,
        createEngine: () -> FakeEngine = { FakeEngine() },
        powerOnFronts: PowerOnFronts = PowerOnFronts.NONE
    ) = MachineFamily(
        id = id,
        maker = id.uppercase(),
        machines = FamilyMachines(models, slots, RomCatalog(emptyList()), FrameSize(320, 200), createEngine, powerOnFronts),
        library = FamilyLibrary(games, programs, snapshotUpgrades = emptyList()),
        hints = FamilyHints(HintCatalog.FAMILY_WRITTEN.associateWith { "$id: ${it.key}" }, emptyList(), seenTag = id),
        wordLists = wordLists,
        saveUpgrades = emptyList(),
        createOwners = { error("not built in these tests") }
    )

    private val orb = family(
        "orb", OrbModel.CATALOG, OrbSlots.ALL,
        ORB_GAMES, ORB_READERS.readers, listOf(BuiltInWordList("orb_basic", "ORB BASIC", commands = true))
    )
    private fun kit(
        slots: List<MediaSlot> = KitSlots.ALL,
        wordLists: List<BuiltInWordList> = listOf(BuiltInWordList("kit_basic", "KIT BASIC", commands = true))
    ) = family(
        "kit", KitModel.CATALOG, slots,
        KIT_GAMES, KIT_READERS.readers, wordLists, createEngine = { kitEngines++; FakeEngine() },
        powerOnFronts = { _, romDirectory -> KeyFronts(mapOf("$romDirectory" to KeyFront(emptyList()))) }
    )

    private val machines = AppMachines(listOf(orb, kit()))

    @Test
    fun aFilesMakersAreTheFamiliesWhoseDrivesTakeIt() {
        assertEquals(listOf("ORB"), machines.makersTaking("Lode.dsk"))
        assertEquals(listOf("KIT"), machines.makersTaking("Blocks.KIT"))
        assertEquals("a file no drive takes is no one's", emptyList<String>(), machines.makersTaking("notes.txt"))
    }

    @Test
    fun twoFamiliesCantKeepTheirVideoModesUnderOneSetting() {
        val kitUnderTheOrbsKey = object : MachineModel by KitModel.ONE {
            override val videoModes = VideoModes(KitVideoMode.entries, KitVideoMode.LCD, OrbVideoMode.MODES.settingKey)
        }
        val kit = family(
            "kit", ModelCatalog(listOf(kitUnderTheOrbsKey), kitUnderTheOrbsKey, "kit-custom-profile"),
            KitSlots.ALL, KIT_GAMES, KIT_READERS.readers, emptyList()
        )
        assertThrows(IllegalArgumentException::class.java) { AppMachines(listOf(orb, kit)) }
    }

    @Test
    fun theModelsAreEveryFamilysWithTheFirstsAsTheApps() {
        assertEquals(OrbModel.entries + KitModel.entries, machines.models.all)
        assertEquals(OrbModel.DEFAULT, machines.models.default)
        assertEquals(OrbModel.CATALOG.keyboards.profileFormat, machines.models.keyboards.profileFormat)
        assertSame(orb, machines.familyOf(OrbModel.GRAND))
        assertEquals("kit", machines.familyOf(KitModel.ONE).id)
    }

    /** SYS → MODEL lists each family's models under its maker, in the families' order. */
    @Test
    fun theModelsAreListedUnderTheirMakers() {
        assertEquals(listOf("ORB", "KIT"), machines.makers.map { it.maker })
        assertEquals(listOf(OrbModel.entries, KitModel.entries), machines.makers.map { it.models })
    }

    @Test
    fun theDrivesReadersWordListsAndGamesAreEveryFamilys() {
        assertEquals(OrbSlots.ALL + KitSlots.ALL, machines.slots)
        assertSame(OrbPrograms, machines.programs.of(OrbModel.MARK_GROUP).forDisk("Lode.dsk"))
        assertSame(KitPrograms, machines.programs.of(KitModel.GROUP).forDisk("Blocks.kit"))
        assertNull("a Kit game's files are the Kit's to read, never the Orb's", machines.programs.of(KitModel.GROUP).forDisk("Lode.dsk"))
        assertEquals(listOf("orb_basic", "kit_basic"), machines.wordLists.map { it.key })
        assertEquals(KitModel.GROUP, machines.games.gamesGroupFor("Blocks.kit"))
    }

    /** A family whose models start no programs reads no disk system; the app reads the others'. */
    @Test
    fun aFamilyThatReadsNoDiskSystemStillJoins() {
        val kit = family("kit", KitModel.CATALOG, KitSlots.ALL, KIT_GAMES, emptyList(), emptyList())
        val machines = AppMachines(listOf(orb, kit))
        assertSame(OrbPrograms, machines.programs.of(OrbModel.MARK_GROUP).forDisk("Lode.dsk"))
        assertNull("the kit reads no disks", machines.programs.of(KitModel.GROUP).forDisk("Blocks.kit"))
        assertNull("and says so, naming no other machine's", machines.programs.of(KitModel.GROUP).reads)
    }

    /** WORDS's book on a machine has English and its own family's lists, not another family's. */
    @Test
    fun eachKeyboardsBookHasItsFamilysListsOnly() {
        assertEquals(listOf("english", "orb_basic"), machines.wordListCatalog(OrbKeyboard.FULL).lists.map { it.key })
        assertEquals(listOf("english", "kit_basic"), machines.wordListCatalog(KitKeyboard).lists.map { it.key })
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

    /** Before a start, a model's keys are its own family's: the Kit's from its ROMs, the Orb's plain. */
    @Test
    fun aModelsKeysBeforeAStartAreItsFamilys() {
        assertEquals(KeyFronts.NONE, machines.powerOnFronts.read(OrbModel.GRAND, "roms"))
        assertEquals(setOf("roms"), machines.powerOnFronts.read(KitModel.ONE, "roms").byAction.keys)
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
