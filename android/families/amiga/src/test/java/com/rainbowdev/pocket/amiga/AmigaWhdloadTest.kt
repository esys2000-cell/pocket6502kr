package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.core.engineStart
import com.rainbowdev.pocket.library.ProgramSuggestion
import com.rainbowdev.pocket.library.StartFile
import com.rainbowdev.pocket.libretro.CoreFolders
import com.rainbowdev.pocket.libretro.GamePlan
import com.rainbowdev.pocket.media.LhaArchive
import com.rainbowdev.pocket.roms.RomCatalog
import com.rainbowdev.pocket.roms.RomRecognition
import com.rainbowdev.pocket.roms.RomStatus
import com.rainbowdev.pocket.roms.RomValidationState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * A WHDLoad game's start ([AmigaWhdload]) on stand-ins for the player's
 * files (src/test/resources/whdload, made by jlha): WHDLoad's package and
 * Aminet's in their own layouts, a game with one slave, one with two.
 */
class AmigaWhdloadTest {
    @get:Rule val temp = TemporaryFolder()

    private fun resource(name: String) = File(javaClass.getResource("/whdload/$name")!!.toURI())

    private val roms by lazy { temp.newFolder("roms") }
    private val saves by lazy { temp.newFolder("saves") }
    private val system by lazy { temp.newFolder("system") }
    private val folders by lazy { AmigaWhdload.Folders(saves, system) }

    /** The player's ROM files, under the names the app keeps them by. */
    private fun withPackages() {
        resource("WHDLoad_usr.lha").copyTo(File(roms, AmigaRoms.WHDLOAD.canonicalName))
        resource("skick346.lha").copyTo(File(roms, AmigaRoms.KICKSTART_TABLES.canonicalName))
    }

    private fun kickstart13(bytes: ByteArray) = File(roms, AmigaRoms.KICKSTART_13.canonicalName).writeBytes(bytes)

    @Test
    fun theFolderHasWhdloadOurScriptAndTheKickstartsWithTheirTables() {
        withPackages()
        val chip = ByteArray(AmigaCoreModel.A500.kickstartBytes) { it.toByte() }
        kickstart13(chip + chip)
        val prepared = AmigaWhdload(roms).prepare(resource("Bonus.lha"), program = null, folders)

        assertEquals(AmigaWhdload.Prepared.Ready(WhdloadProgram("Bonus/Bonus.slave", "Bonus/Bonus.slave", emptyList())), prepared)
        val helper = File(saves, AmigaWhdload.HELPER)
        val whdload = LhaArchive(resource("WHDLoad_usr.lha"))
        assertArrayEquals("WHDLoad from the player's package", whdload.read(whdload.find("WHDLoad/C/WHDLoad")!!), File(helper, "C/WHDLoad").readBytes())
        assertEquals(
            "into the slave's folder, then WHDLoad with it, its saves in WHDSaves:",
            "CD \"DH0:Bonus\"\nWHDLoad:C/WHDLoad \"Bonus.slave\" Preload SavePath=WHDSaves:\n",
            File(helper, "S/Startup-Sequence").readText()
        )
        assertArrayEquals("Kickstart 1.3 as its chip: the first half of the 512 KB copy", chip, File(helper, "Devs/Kickstarts/kick34005.A500").readBytes())
        assertEquals("RTB-A500-13", File(helper, "Devs/Kickstarts/kick34005.A500.RTB").readText())
        assertFalse("no Kickstart 3.1 of the player's: none for WHDLoad either", File(helper, "Devs/Kickstarts/kick40068.A1200").exists())
        assertEquals("WHDLoad's preferences, where PUAE takes them from", "Splash=0\n", File(system, "WHDLoad.prefs").readText())
    }

    @Test
    fun aKickstartOfItsChipsOwnSizeGoesInAsItIs() {
        withPackages()
        val chip = ByteArray(AmigaCoreModel.A500.kickstartBytes) { (it * 7).toByte() }
        kickstart13(chip)
        AmigaWhdload(roms).prepare(resource("Bonus.lha"), program = null, folders)
        assertArrayEquals(chip, File(saves, "${AmigaWhdload.HELPER}/Devs/Kickstarts/kick34005.A500").readBytes())
    }

    @Test
    fun withoutThePackagesAWhdloadGameCantStartAndSaysWhereToAddThem() {
        assertEquals(AmigaWhdload.Prepared.CantStart(AmigaWhdload.NEEDS_PACKAGES), AmigaWhdload(roms).prepare(resource("Bonus.lha"), null, folders))
    }

    @Test
    fun romSetupKnowsWhdloadByItsVersionAndRefusesOneTooOld() {
        assertEquals(RomRecognition.Is("WHDLOAD 20.1"), AmigaWhdload.WHDLOAD_PACKAGE.recognise(resource("WHDLoad_usr.lha")))
        assertEquals(RomRecognition.Not("WHDLOAD 17.2: 18.2 OR LATER NEEDED"), AmigaWhdload.WHDLOAD_PACKAGE.recognise(resource("WHDLoad_old.lha")))
        assertEquals(RomRecognition.Not("NOT WHDLOAD'S PACKAGE"), AmigaWhdload.WHDLOAD_PACKAGE.recognise(resource("skick346.lha")))
        assertEquals(RomRecognition.Not("NOT AN LHA ARCHIVE"), AmigaWhdload.WHDLOAD_PACKAGE.recognise(temp.newFile("x.lha").apply { writeText("hello") }))
        assertEquals(
            RomStatus(AmigaRoms.WHDLOAD, RomValidationState.VALID, "WHDLOAD 20.1"),
            RomCatalog.check(resource("WHDLoad_usr.lha"), AmigaRoms.WHDLOAD)
        )
    }

    @Test
    fun romSetupKnowsTheKickstartTablesByTheTablesInside() {
        assertEquals(RomRecognition.Is("KICKSTART TABLES"), AmigaWhdload.KICKSTART_TABLE_PACKAGE.recognise(resource("skick346.lha")))
        assertEquals(RomRecognition.Not("NO kick34005.A500.RTB"), AmigaWhdload.KICKSTART_TABLE_PACKAGE.recognise(resource("WHDLoad_usr.lha")))
    }

    @Test
    fun onlyTheA1200sHaveTheHardDriveAndBootFromItFirst() {
        for (model in AmigaModel.entries) {
            val hasIt = AmigaSlots.HD in model.slots
            assertEquals("${model.label}: WHDLoad needs Kickstart 2.0 or later", model.core.runsWhdload, hasIt)
            if (hasIt) assertEquals(listOf(AmigaSlots.HD, AmigaSlots.DF0), model.bootOrder)
            else assertEquals(listOf(AmigaSlots.DF0), model.bootOrder)
        }
    }

    @Test
    fun thePackagesAreNeededOnlyWithAGameInTheHardDrive() {
        val a1200 = AmigaModel.A1200
        assertEquals("a floppy game: the Kickstart alone", listOf(AmigaRoms.KICKSTART_31_A1200), AmigaRoms.catalog.requiredFor(a1200, withMedia = setOf(AmigaSlots.DF0.id)))
        assertEquals(
            "a WHDLoad game: WHDLoad and the tables too",
            listOf(AmigaRoms.KICKSTART_31_A1200, AmigaRoms.WHDLOAD, AmigaRoms.KICKSTART_TABLES),
            AmigaRoms.catalog.requiredFor(a1200, withMedia = setOf(AmigaSlots.HD.id))
        )
    }

    @Test
    fun onlyAModelThatRunsWhdloadStartsPrograms() {
        for (model in AmigaModel.entries) assertEquals(model.label, model.core.runsWhdload, model.startsPrograms)
    }

    private fun files(name: String) = AmigaWhdloadPrograms.files(name, resource(name).readBytes())!!

    @Test
    fun aGamesProgramsAreItsWhdloadIconsAsOnWorkbench() {
        val files = files("Icons.lha")
        assertEquals(
            "each icon that runs WHDLoad on a slave here is a program; the drawer's and the ReadMe's aren't",
            mapOf("Game/Game.info" to AmigaWhdloadGame.ICON, "Game/Game AGA.info" to AmigaWhdloadGame.ICON),
            files.filter { it.startType == AmigaWhdloadGame.ICON }.associate { it.name to it.startType }
        )
        assertEquals(null, files.single { it.name == "Game.info" }.startType)
        assertEquals(null, files.single { it.name == "Game/ReadMe.info" }.startType)
        assertEquals(setOf("Game/Game.info", "Game/Game AGA.info"), AmigaWhdloadGame.programPaths(files).toSet())
        assertEquals(
            "BOOT asks between them, named as the icons",
            setOf(ProgramSuggestion("Game", "Game/Game.info"), ProgramSuggestion("Game AGA", "Game/Game AGA.info")),
            AmigaWhdloadPrograms.bootChoices(files)!!.toSet()
        )
        assertEquals("PROGRAMS offers the same", AmigaWhdloadPrograms.bootChoices(files), AmigaWhdloadPrograms.suggestions(files))
    }

    @Test
    fun oneIconIsTheProgramBootStartsWhateverItsSlaveIsCalled() {
        val files = files("OneIcon.lha")
        assertEquals(null, AmigaWhdloadPrograms.bootChoices(files))
        val main = AmigaWhdloadGame(LhaArchive(resource("OneIcon.lha"))).main()
        assertEquals(WhdloadProgram("Game/Game.info", "Game/GameAGA.slave", emptyList()), main)
    }

    @Test
    fun withoutIconsTheSlavesAreThePrograms() {
        assertEquals("one: BOOT starts it", null, AmigaWhdloadPrograms.bootChoices(files("Bonus.lha")))
        assertEquals("Bonus/Bonus.slave", AmigaWhdloadGame(LhaArchive(resource("Bonus.lha"))).main()?.path)
        assertEquals(
            "two: BOOT asks, whatever they're called",
            setOf(ProgramSuggestion("Duo", "Duo/Duo.slave"), ProgramSuggestion("DuoAGA", "Duo/DuoAGA.slave")),
            AmigaWhdloadPrograms.bootChoices(files("Duo.lha"))!!.toSet()
        )
        assertEquals(null, AmigaWhdloadGame(LhaArchive(resource("Twin.lha"))).main())
        assertEquals(null, AmigaWhdloadPrograms.files("broken.lha", ByteArray(40) { 1 }))
    }

    @Test
    fun anIconsProgramStartsWithItsSettingsAsItsIconWouldGiveThem() {
        withPackages()
        val whdload = AmigaWhdload(roms)
        assertEquals(
            "several programs: BOOT can't choose", AmigaWhdload.Prepared.CantStart(AmigaWhdload.SEVERAL_PROGRAMS),
            whdload.prepare(resource("Icons.lha"), null, folders)
        )
        assertTrue(whdload.prepare(resource("Icons.lha"), "Game/Game.info", folders) is AmigaWhdload.Prepared.Ready)
        assertEquals(
            "its slave, PRELOAD and CUSTOM1 from its icon (not its bracketed one or its comment), saves in WHDSaves:",
            "CD \"DH0:Game\"\nWHDLoad:C/WHDLoad \"Game.slave\" Preload Custom1=1 SavePath=WHDSaves:\n",
            File(saves, "${AmigaWhdload.HELPER}/S/Startup-Sequence").readText()
        )
        whdload.prepare(resource("Icons.lha"), "Game/Game AGA.info", folders)
        assertEquals(
            "a setting with a space, quoted",
            "CD \"DH0:Game\"\nWHDLoad:C/WHDLoad \"GameAGA.slave\" Preload Data=\"my data\" SavePath=WHDSaves:\n",
            File(saves, "${AmigaWhdload.HELPER}/S/Startup-Sequence").readText()
        )
    }

    @Test
    fun startAProgramStartsTheProgramChosen() {
        withPackages()
        File(roms, AmigaRoms.KICKSTART_31_A1200.canonicalName).writeBytes(ByteArray(AmigaCoreModel.A1200.kickstartBytes))
        val start = AmigaWhdloadPrograms.start(StartFile("Twin.lha", "Twin/TwinECS.slave", AmigaWhdloadGame.SLAVE), "TwinECS")
        val plan = AmigaMachine().game(
            engineStart(model = AmigaModel.A1200, media = mapOf(AmigaSlots.HD.id to resource("Twin.lha").path), romDirectory = roms.path, familyStart = start),
            CoreFolders(game = temp.newFolder(), saves = saves)
        )
        assertTrue("it starts: $plan", plan is GamePlan.Ready)
        assertEquals(
            "CD \"DH0:Twin\"\nWHDLoad:C/WHDLoad \"TwinECS.slave\" Preload SavePath=WHDSaves:\n",
            File(saves, "${AmigaWhdload.HELPER}/S/Startup-Sequence").readText()
        )
    }
}

