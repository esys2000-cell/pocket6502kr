package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.D2
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.GameChoice
import com.rainbowdev.pocket.core.HD
import com.rainbowdev.pocket.core.KitModel
import com.rainbowdev.pocket.core.KitSlots
import com.rainbowdev.pocket.core.LastModels
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.ModelCatalog
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.orbMachineUi
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.OrbRom
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.OrbVideoMode
import com.rainbowdev.pocket.core.ResetAction
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.core.switchedTo
import com.rainbowdev.pocket.media.WriteBackResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineBootTest {
    private val rig = MachineRig()
    private val engine = rig.engine
    private val machine = rig.machine
    private val drives = rig.drives
    private val machineUi = rig.machineUi
    private val running = rig.running
    private val dialog = rig.dialog
    private val roms = rig.roms
    private val models = rig.models
    private val boot = rig.boot

    @After
    fun tearDown() = rig.close()

    private fun game(name: String, keep: Set<SlotId> = emptySet(), grand: Boolean = false, rom: OrbRom? = null) =
        GameBoot(rig.userFile(name), name, "Games/$name", keep, name.substringBefore('.'), setOf(name),
            groups = listOf(if (grand) OrbModel.GRAND_GROUP else OrbModel.MARK_GROUP), romChoice = rom)

    @Test
    fun aColdBootStartsTheDrivesWithTheKeptWriteProtect() = runBlocking {
        drives.insert(D1, "Karateka.dsk", "Games/Karateka.dsk")
        drives.insert(D2, "Data.dsk")
        drives.setWriteProtected(D2, true)
        assertEquals(emptyList<String>(), boot.bootFromDrives())
        assertTrue(machine.alive)
        assertTrue(machineUi.current.emuRunning)
        assertEquals("Karateka.dsk", running.current?.bootDisk)
        assertTrue("protect 2 true" in engine.calls)
        assertEquals(1, rig.starts)
    }

    @Test
    fun aStartAsksForTheRomItRunsOnSoAMissingOneIsLookedFor() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        boot.bootDrives(null, romChoice = OrbRom.ROM_A)
        assertEquals("the ROM check knows which alternative this start needs", listOf<RomChoice?>(OrbRom.ROM_A), roms.choicesBeforeBoot)
    }

    @Test
    fun asTheAppClosesTheMachineStopsAndItsDisksAreWrittenBack() = runBlocking {
        drives.insert(D1, "Karateka.dsk", "Games/Karateka.dsk")
        boot.bootFromDrives()
        drives.log.clear()
        boot.abandon()
        assertFalse("no more calls from the screen", machine.alive)
        rig.awaitControlThread()
        assertEquals("stopped on the control thread", "stop", engine.calls.last())
        assertTrue("then every drive written back: ${drives.log}", "writeBack 1" in drives.log)
    }

    @Test
    fun aBootGivesTheModelItsVideoModeAndAModelWithNoneNone() = runBlocking {
        machineUi.update { it.copy(videoMode = OrbVideoMode.AMBER) }
        boot.boot(null, romChoice = null)
        assertEquals(OrbVideoMode.AMBER, engine.lastStart?.settings?.videoMode)
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        boot.boot(null, romChoice = null)
        assertEquals(null, engine.lastStart?.settings?.videoMode)
    }

    @Test
    fun theRomsStopABootBeforeAnythingStarts() = runBlocking {
        roms.canBoot = false
        assertNull(boot.bootDrives(null, romChoice = null))
        assertFalse(machine.alive)
        assertTrue(engine.calls.isEmpty())
    }

    @Test
    fun missingRomsOpenRomSetupInsteadOfStarting() = runBlocking {
        val rom = roms.missingOne()
        boot.start(null, romChoice = null)
        assertFalse(machine.alive)
        assertEquals(listOf("Missing required ROMs: $rom"), roms.setups)
    }

    @Test
    fun aFailedStartSaysWhy() = runBlocking {
        engine.initResult = EngineStartResult.NotStarted(StartProblem.Failed("bad disk image"))
        boot.start(null, romChoice = null)
        assertFalse(machineUi.current.emuRunning)
        assertEquals("The machine couldn't start: bad disk image", dialog.current)
        assertTrue(roms.setups.isEmpty())
    }

    @Test
    fun aRomTheEngineMissesOpensRomSetupNamingIt() = runBlocking {
        engine.initResult = EngineStartResult.NotStarted(StartProblem.MissingRom(listOf("ROM3", "ROM1")))
        boot.start(null, romChoice = null)
        assertFalse(machineUi.current.emuRunning)
        assertEquals(listOf("Missing ROM: ROM3 or ROM1"), roms.setups)
        assertEquals("", dialog.current)
    }

    @Test
    fun aStartStepRunsBeforeABootOfItsModelsOnly() = runBlocking {
        rig.stepWarnings = listOf("Couldn't put the Grand System disk in D1")
        assertEquals(emptyList<String>(), boot.boot(null, romChoice = null))
        assertEquals(0, rig.stepRuns)
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        assertEquals(rig.stepWarnings, boot.boot(null, romChoice = null))
        // A save state starts its own drives: no start step.
        assertEquals(emptyList<String>(), boot.start(null, romChoice = null))
        assertEquals(1, rig.stepRuns)
    }

    @Test
    fun aGrandRestartWithTheSystemDiskInD1KeepsTheGameInD2Running() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        val gate = RunningGame("Gate", "Gate.po", "Games/Gate.po", setOf("Gate.po"))
        running.update { gate }
        drives.insert(D1, "System.po")
        drives.insert(D2, "Gate.po", "Games/Gate.po")
        rig.gameDrive = D2
        assertEquals(gate, boot.gameFromDrives())
        // On a Mark, D1 is what starts.
        machineUi.update { it.switchedTo(OrbModel.MARK_III_PLUS) }
        assertEquals("System.po", boot.gameFromDrives()?.bootDisk)
    }

    @Test
    fun aColdBootStartsTheFirstDriveOfTheModelsBootOrderThatHasADisk() {
        assertNull(boot.gameFromDrives())
        drives.insert(D1, "Rocky's Boots.dsk")
        assertEquals("Rocky's Boots.dsk", boot.gameFromDrives()?.bootDisk)
        // The hard disk starts before D1, though the screens list it after.
        drives.insert(HD, "Total Replay.hdv", "Total Replay.hdv")
        assertEquals(RunningGame(null, "Total Replay.hdv", "Total Replay.hdv"), boot.gameFromDrives())
        drives.insert(OrbSlots.CARTRIDGE.id, "Blocks.crt")
        assertEquals("Blocks.crt", boot.gameFromDrives()?.bootDisk)
    }

    @Test
    fun bootingAFloppyGameResetsAndTakesOutOtherGamesDisks() = runBlocking {
        drives.insert(D1, "Old.dsk")
        boot.bootDrives(null, romChoice = null)
        drives.insert(D2, "Other.dsk")
        engine.calls.clear()
        boot.bootGame(game("Karateka.dsk"))
        assertFalse(drives.hasDisk(D2))
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertEquals(listOf("eject 1", "insert 1", "eject 2", "reset"), engine.calls)
        assertEquals("Karateka", running.current?.title)
    }

    /** Found on the phone: the Atari's cartridge, still in, was taken out of AppleWin, which has no such drive, and the app crashed. */
    @Test
    fun bootingAGameLeavesAnotherFamilysCartridgeInItsPort() = runBlocking {
        MachineRig(slots = OrbSlots.ALL + KitSlots.ALL).use { twoFamilies ->
            twoFamilies.drives.insert(KitSlots.CARTRIDGE.id, "Lode Runner.kit")
            twoFamilies.drives.insert(D1, "Old.dsk")
            twoFamilies.boot.bootDrives(null, romChoice = null)
            val name = "Karateka.dsk"
            twoFamilies.boot.bootGame(
                GameBoot(twoFamilies.userFile(name), name, null, emptySet(), "Karateka", setOf(name), groups = listOf(OrbModel.MARK_GROUP))
            )
            assertEquals("Karateka.dsk", twoFamilies.drives.fileName(D1))
            assertEquals("the Kit's cartridge is kept for the Kit's next start", "Lode Runner.kit", twoFamilies.drives.fileName(KitSlots.CARTRIDGE.id))
            assertTrue(twoFamilies.machine.alive)
        }
    }

    /**
     * A file two families' drives take (the Orb's and the Kit's `.crt`) goes in
     * the drive of the machine its card is for, not the first family's.
     */
    @Test
    fun aSharedFormatsGameGoesInItsOwnMachinesDrive() = runBlocking {
        val both = ModelCatalog(OrbModel.entries + KitModel.entries, OrbModel.DEFAULT, profileFormat = "orb-custom-profile")
        val ui = orbMachineUi().copy(lastModels = LastModels.of(both, { null }, OrbModel.DEFAULT.storedId))
        MachineRig(ui, slots = OrbSlots.ALL + KitSlots.ALL).use { twoFamilies ->
            val name = "Blocks.crt"
            twoFamilies.boot.bootGame(
                GameBoot(twoFamilies.userFile(name), name, null, emptySet(), "Blocks", setOf(name), groups = listOf(KitModel.GROUP))
            )
            assertEquals("the Kit's port, not the Orb's", name, twoFamilies.drives.fileName(KitSlots.CARTRIDGE.id))
            assertFalse("the Orb's port stays empty", twoFamilies.drives.hasDisk(OrbSlots.CARTRIDGE.id))
        }
    }

    @Test
    fun bootingKeepsThisGamesOtherDisk() = runBlocking {
        drives.insert(D2, "Ultima Side B.dsk")
        boot.bootGame(game("Ultima Side A.dsk", keep = setOf(D2)))
        assertEquals("Ultima Side B.dsk", drives.fileName(D2))
        assertTrue(machine.alive)
    }

    /** The disk goes to the booting slot that takes it: a hard disk's, which only starts at power on. */
    @Test
    fun aHardDiskGameGoesInTheHardDiskAndRestarts() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootDrives(null, romChoice = null)
        engine.calls.clear()
        boot.bootGame(game("Total Replay.hdv"))
        assertEquals("Total Replay.hdv", drives.fileName(HD))
        assertFalse(drives.hasDisk(D1))
        assertTrue("reset" !in engine.calls)
        assertTrue("stop" in engine.calls && "init" in engine.calls)
    }

    /** A zip goes where the disk the card read inside it goes. */
    @Test
    fun aZippedGameGoesInTheDriveOfItsDisk() = runBlocking {
        val zip = game("Total Replay.zip")
        drives.zipDisks[zip.uri] = "Total Replay.hdv"
        boot.bootGame(zip.copy(disk = "Total Replay.hdv"))
        assertEquals("Total Replay.zip", drives.fileName(HD))
        assertFalse(drives.hasDisk(D1))
    }

    @Test
    fun aTapeGameGoesInTheTapeDeck() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootDrives(null, romChoice = null)
        engine.calls.clear()
        boot.bootGame(game("Pitfall.tap"))
        assertEquals("Pitfall.tap", drives.fileName(OrbSlots.TAPE.id))
        assertFalse(drives.hasDisk(D1))
        assertTrue("reset" in engine.calls)
    }

    /** The cartridge port takes media only at power on, so the machine restarts. */
    @Test
    fun aCartridgeGoesInThePortAndRestarts() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootDrives(null, romChoice = null)
        engine.calls.clear()
        boot.bootGame(game("Gorf.crt"))
        assertEquals("Gorf.crt", drives.fileName(OrbSlots.CARTRIDGE.id))
        assertTrue("reset" !in engine.calls)
        assertTrue("stop" in engine.calls && "init" in engine.calls)
    }

    @Test
    fun aDiskNoBootingSlotTakesIsSaidAndChangesNothing() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootDrives(null, romChoice = null)
        engine.calls.clear()
        boot.bootGame(game("Notes.txt"))
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertEquals(emptyList<String>(), engine.calls)
        assertEquals("Notes.txt can't be started: this machine has no drive for it.", dialog.current)
    }

    @Test
    fun takingAHardDiskOutRestartsTheMachine() = runBlocking {
        drives.insert(HD, "Total Replay.hdv")
        boot.bootDrives(null, romChoice = null)
        engine.calls.clear()
        boot.bootGame(game("Karateka.dsk"))
        assertFalse(drives.hasDisk(HD))
        assertTrue("reset" !in engine.calls)
        assertTrue("stop" in engine.calls && "init" in engine.calls)
    }

    @Test
    fun aGrandGameSwitchesTheModelAndStartsANewMachine() = runBlocking {
        boot.bootGame(game("Gate.2mg", grand = true))
        assertEquals(listOf(OrbModel.GRAND), models)
        assertTrue(machine.alive)
        assertEquals(OrbModel.GRAND.storedId, machineUi.current.model.storedId)
    }

    @Test
    fun aGameStartsOnItsOwnModelAndAutoGamesStillStartOnTheFamilys() = runBlocking {
        boot.bootGame(game("Karateka.dsk").copy(model = GameChoice.Own(OrbModel.MARK_I)))
        assertEquals(listOf<MachineModel>(OrbModel.MARK_I), models)
        assertEquals("the game's own: its family's stays", listOf(ModelUse.GROUPS_UNCHANGED), rig.modelUses)
        assertEquals(OrbModel.DEFAULT, machineUi.current.lastModels.forFamily(OrbModel.FAMILY))

        boot.bootGame(game("Ultima.dsk"))
        assertEquals("a game on AUTO starts on the family's again", listOf(OrbModel.MARK_I, OrbModel.DEFAULT), models)
    }

    /** The Grand chosen in SYS → MODEL is the family's: a game its drives take starts on it too. */
    @Test
    fun aGameTheFamilysLastModelTakesStartsOnIt() = runBlocking {
        machineUi.update { it.copy(lastModels = it.lastModels.using(OrbModel.GRAND)) }
        boot.bootGame(game("Karateka.dsk").copy(groups = listOf(OrbModel.MARK_GROUP, OrbModel.GRAND_GROUP)))
        assertEquals(listOf<MachineModel>(OrbModel.GRAND), models)
        boot.bootGame(game("Ultima.dsk"))
        assertEquals("one only the Marks take starts on their default", listOf(OrbModel.GRAND, OrbModel.DEFAULT), models)
    }

    @Test
    fun aGameStartsOnItsCatalogsModelWhichLeavesSysAsItWas() = runBlocking {
        boot.bootGame(game("Karateka.dsk").copy(catalogModel = OrbModel.MARK_I))
        assertEquals(listOf<MachineModel>(OrbModel.MARK_I), models)
        assertEquals("the catalog's is the game's: its family's stays", listOf(ModelUse.GROUPS_UNCHANGED), rig.modelUses)
        assertEquals(OrbModel.DEFAULT, machineUi.current.lastModels.forFamily(OrbModel.FAMILY))
    }

    @Test
    fun aGrandGameStartsOnTheRomItsCardChose() = runBlocking {
        boot.bootGame(game("Alien Mind.2mg", grand = true, rom = OrbRom.ROM_A))
        assertEquals(OrbRom.ROM_A, roms.romsAsked.last())
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
        assertEquals(OrbRom.ROM_A, machine.romChoice)
    }

    @Test
    fun aGrandGameWithNoChoiceStartsOnAutosRomAndKeepsIt() = runBlocking {
        roms.grandRoms = setOf(OrbRom.ROM_A)
        boot.bootGame(game("Gate.2mg", grand = true))
        assertNull("AUTO: either ROM will do", roms.romsAsked.last())
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
        // Its saves and RESET use the ROM it started on, whatever is added later.
        assertEquals(OrbRom.ROM_A, machine.romChoice)
    }

    @Test
    fun aChosenRomThatIsntThereOpensRomSetupSayingSo() = runBlocking {
        roms.grandRoms = setOf(OrbRom.ROM_B)
        boot.bootGame(game("Alien Mind.2mg", grand = true, rom = OrbRom.ROM_A))
        assertFalse(machine.alive)
        assertEquals(listOf("This game runs on Grand ROM A. Missing: Grand_A.rom"), roms.setups)
    }

    @Test
    fun aMissingChosenRomChangesNothingWhenTheModelWouldSwitch() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootFromDrives()
        roms.grandRoms = setOf(OrbRom.ROM_B)
        boot.bootGame(game("Alien Mind.2mg", grand = true, rom = OrbRom.ROM_A))
        assertTrue("no model switch", models.isEmpty())
        assertTrue("the Orb Mark I game still runs", machine.alive)
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertEquals(listOf("This game runs on Grand ROM A. Missing: Grand_A.rom"), roms.setups)
    }

    @Test
    fun aDiskGoneFromTheFolderChangesNothingWhenTheModelWouldSwitch() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootFromDrives()
        val before = running.current
        boot.bootGame(game("Gate.2mg", grand = true).copy(uri = "content://games/Gone.2mg"))
        assertTrue("no model switch", models.isEmpty())
        assertTrue("the Orb Mark I game still runs", machine.alive)
        assertEquals(before, running.current)
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertTrue(dialog.current.startsWith("Gate.2mg isn't in the folder any more."))
    }

    @Test
    fun aRestartKeepsTheRomTheGameRunsOn() = runBlocking {
        boot.bootGame(game("Alien Mind.2mg", grand = true, rom = OrbRom.ROM_A))
        engine.lastStart = null
        boot.restart()
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
        assertEquals(OrbRom.ROM_A, machine.romChoice)
    }

    /** RESET starts what's in the drives on the ROM the machine is on, whatever AUTO would pick now. */
    @Test
    fun aResetStaysOnTheRomTheMachineIsOn() = runBlocking {
        machineUi.update { it.switchedTo(OrbModel.GRAND) }
        roms.grandRoms = setOf(OrbRom.ROM_A)
        boot.bootFromDrives()
        roms.grandRoms = setOf(OrbRom.ROM_A, OrbRom.ROM_B)
        drives.insert(D1, "Other.2mg")
        boot.bootForReset(ResetAction.RESTART)
        assertEquals(OrbRom.ROM_A, engine.lastStart?.romChoice)
    }

    @Test
    fun aMarkStartHasNoGrandRom() = runBlocking {
        boot.bootGame(game("Karateka.dsk", rom = OrbRom.ROM_A))
        assertNull(roms.romsAsked.last())
        assertNull(engine.lastStart?.romChoice)
        assertNull(machine.romChoice)
    }

    /** SYS → MODEL on the model a game started on (its own): it keeps running, and is AUTO's from now on. */
    @Test
    fun choosingTheRunningModelMakesItAutosWithoutSwitchingOff() = runBlocking {
        boot.bootGame(game("Karateka.dsk").copy(model = GameChoice.Own(OrbModel.MARK_I)))
        assertEquals("the game's own left AUTO's as it was", OrbModel.DEFAULT, machineUi.current.lastModels.forFamily(OrbModel.FAMILY))
        var poweredOff = false
        boot.chooseModel(OrbModel.MARK_I) { poweredOff = true }
        assertFalse("it's running already: nothing to switch off", poweredOff)
        assertTrue(machine.alive)
        assertEquals("but it's the family's AUTO now", OrbModel.MARK_I, machineUi.current.lastModels.forFamily(OrbModel.FAMILY))
    }

    @Test
    fun aModelWithoutItsRomsIsNotSwitchedToAndTheGameCarriesOn() = runBlocking {
        boot.bootDrives(null, romChoice = null)
        roms.missingOne()
        var poweredOff = false
        boot.chooseModel(OrbModel.MARK_I) { poweredOff = true }
        assertTrue(models.isEmpty())
        assertTrue(roms.setups.single().startsWith("The Mark I requires: "))
        assertFalse("ROM setup opened: the running game isn't switched off for nothing", poweredOff)
        assertTrue(machine.alive)
    }

    @Test
    fun theSettingsAreReadBackOnlyAfterASaveStateLoads() = runBlocking {
        // A load can change what the machine has (the Grand's Chime):
        // SYS > AUDIO reads it in onStarted, so that must come after afterInit.
        var startsAtLoad = -1
        boot.start(null, romChoice = null, afterInit = { startsAtLoad = rig.starts; emptyList() })
        assertEquals("onStarted hadn't run when the state loaded", 0, startsAtLoad)
        assertEquals(1, rig.starts)
    }

    /** Stops the machine as SYS → POWER OFF would, counting the times it's asked to. */
    private var powerOffs = 0
    private val powerOff: suspend () -> Unit = { powerOffs++; boot.stop() }

    @Test
    fun aChosenModelIsAlwaysLeftSwitchedOff() = runBlocking {
        boot.chooseModel(OrbModel.MARK_I, powerOff)
        assertEquals(listOf(OrbModel.MARK_I), models)
        assertEquals("nothing was running: nothing to switch off", 0, powerOffs)
        assertEquals(0, rig.starts)
        boot.bootDrives(null, romChoice = null)
        boot.chooseModel(OrbModel.MARK_I, powerOff)
        assertEquals("already the model: nothing to switch off", 0, powerOffs)
        assertTrue(machine.alive)
        boot.chooseModel(OrbModel.GRAND, powerOff)
        assertEquals("each choice is kept, the running one too", listOf(OrbModel.MARK_I, OrbModel.MARK_I, OrbModel.GRAND), models)
        assertEquals("the running game is switched off as POWER OFF does", 1, powerOffs)
        assertEquals("the new model isn't started", 1, rig.starts)
        assertFalse(machine.alive)
        assertFalse(machineUi.current.emuRunning)
    }

    @Test
    fun theRunningGameIsSwitchedOffBeforeTheModelChanges() = runBlocking {
        boot.bootDrives(null, romChoice = null)
        val ranOn = machineUi.current.model
        var modelWhenOff: MachineModel? = null
        boot.chooseModel(OrbModel.GRAND) { modelWhenOff = machineUi.current.model; boot.stop() }
        assertEquals("its session is saved as the model it ran on", ranOn, modelWhenOff)
        assertEquals(OrbModel.GRAND, machineUi.current.model)
    }

    @Test
    fun resetStartsWhatIsInTheDrives() = runBlocking {
        assertEquals(ResetAction.COLD_BOOT, boot.resetAction())
        drives.insert(D1, "Karateka.dsk")
        boot.bootForReset(ResetAction.COLD_BOOT)
        assertEquals(ResetAction.WARM_RESET, boot.resetAction())
        drives.insert(D1, "Lode Runner.dsk")
        boot.warmReset()
        assertEquals("Lode Runner.dsk", running.current?.bootDisk)
        // A start already made by something else isn't made again.
        engine.calls.clear()
        boot.bootForReset(ResetAction.COLD_BOOT)
        assertTrue(engine.calls.isEmpty())
    }

    /** The HD RESET bug: a hard disk put in while running can't boot from a reset. */
    @Test
    fun resetAfterPuttingAHardDiskInRestarts() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootDrives(null, romChoice = null)
        drives.insert(HD, "Total Replay.hdv")
        assertEquals(ResetAction.RESTART, boot.resetAction())
        // Started with it in: from then on a reset boots it, even another hard disk.
        boot.restart()
        assertEquals(ResetAction.WARM_RESET, boot.resetAction())
        drives.insert(HD, "Nox Archaist.hdv")
        assertEquals(ResetAction.WARM_RESET, boot.resetAction())
    }

    @Test
    fun stopAndWriteBackReportsWhatCouldNotBeSaved() = runBlocking {
        drives.insert(D1, "Data.dsk")
        boot.bootDrives(null, romChoice = null)
        drives.writeBackResults[D1] =
            WriteBackResult.Failed("Data.dsk", "folder gone")
        assertEquals(listOf("Couldn't save changes to Data.dsk: folder gone"), boot.stopAndWriteBack())
        assertFalse(machine.alive)
        assertNull(running.current)
    }
}
