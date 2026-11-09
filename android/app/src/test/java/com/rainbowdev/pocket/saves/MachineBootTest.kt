package com.rainbowdev.pocket.saves

import com.pocket6502.core.AppleModel
import com.pocket6502.core.IigsRom
import com.pocket6502.core.VideoMode
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.ResetAction
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartProblem
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.D2
import com.rainbowdev.pocket.media.HD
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

    private fun game(name: String, keep: Set<SlotId> = emptySet(), hardDisk: Boolean = false, iigs: Boolean = false,
                     rom: IigsRom? = null) =
        GameBoot(rig.userFile(name), name, "Games/$name", hardDisk, keep, name.substringBefore('.'), setOf(name),
            group = if (iigs) AppleModel.IIGS_GROUP else AppleModel.APPLE_II_GROUP, romChoice = rom)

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
    fun aBootGivesTheModelItsVideoModeAndAModelWithNoneNone() = runBlocking {
        machineUi.update { it.copy(videoMode = VideoMode.GREEN) }
        boot.boot(null, romChoice = null)
        assertEquals(VideoMode.GREEN, engine.lastStart?.settings?.videoMode)
        machineUi.update { it.copy(model = AppleModel.IIGS) }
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
        assertEquals(listOf("Missing required ROMs: ${rom.spec.canonicalName}"), roms.setups)
    }

    @Test
    fun aFailedStartSaysWhy() = runBlocking {
        engine.initResult = EngineStartResult.NotStarted(StartProblem.Failed("bad disk image"))
        boot.start(null, romChoice = null)
        assertFalse(machineUi.current.emuRunning)
        assertEquals("Emulator initialization failed: bad disk image", dialog.current)
        assertTrue(roms.setups.isEmpty())
    }

    @Test
    fun aRomTheEngineMissesOpensRomSetupNamingIt() = runBlocking {
        engine.initResult = EngineStartResult.NotStarted(StartProblem.MissingRom(listOf("ROM3", "ROM1")))
        boot.start(null, romChoice = null)
        assertFalse(machineUi.current.emuRunning)
        assertEquals(listOf("Missing required user-supplied ROM: ROM3 or ROM1"), roms.setups)
        assertEquals("", dialog.current)
    }

    @Test
    fun aStartStepRunsBeforeABootOfItsModelsOnly() = runBlocking {
        rig.stepWarnings = listOf("Couldn't put the IIgs System disk in D1")
        assertEquals(emptyList<String>(), boot.boot(null, romChoice = null))
        assertEquals(0, rig.stepRuns)
        machineUi.update { it.copy(model = AppleModel.IIGS) }
        assertEquals(rig.stepWarnings, boot.boot(null, romChoice = null))
        // A save state starts its own drives: no start step.
        assertEquals(emptyList<String>(), boot.start(null, romChoice = null))
        assertEquals(1, rig.stepRuns)
    }

    @Test
    fun aIigsRestartWithTheSystemDiskInD1KeepsTheGameInD2Running() = runBlocking {
        machineUi.update { it.copy(model = AppleModel.IIGS) }
        val gate = RunningGame("Gate", "Gate.po", "Games/Gate.po", setOf("Gate.po"))
        running.update { gate }
        drives.insert(D1, "System.po")
        drives.insert(D2, "Gate.po", "Games/Gate.po")
        rig.gameDrive = D2
        assertEquals(gate, boot.gameFromDrives())
        // On the II and IIe, D1 is what starts.
        machineUi.update { it.copy(model = AppleModel.IIE_ENHANCED) }
        assertEquals("System.po", boot.gameFromDrives()?.bootDisk)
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

    @Test
    fun bootingKeepsThisGamesOtherDisk() = runBlocking {
        drives.insert(D2, "Ultima Side B.dsk")
        boot.bootGame(game("Ultima Side A.dsk", keep = setOf(D2)))
        assertEquals("Ultima Side B.dsk", drives.fileName(D2))
        assertTrue(machine.alive)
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
    fun aIigsGameSwitchesTheModelAndStartsANewMachine() = runBlocking {
        boot.bootGame(game("Gate.2mg", iigs = true))
        assertEquals(listOf(AppleModel.IIGS), models)
        assertTrue(machine.alive)
        assertEquals(AppleModel.IIGS.nativeId, machineUi.current.model.storedId)
    }

    @Test
    fun aIigsGameStartsOnTheRomItsCardChose() = runBlocking {
        boot.bootGame(game("Alien Mind.2mg", iigs = true, rom = IigsRom.ROM_01))
        assertEquals(IigsRom.ROM_01, roms.romsAsked.last())
        assertEquals(IigsRom.ROM_01, engine.lastStart?.romChoice)
        assertEquals(IigsRom.ROM_01, machine.romChoice)
    }

    @Test
    fun aIigsGameWithNoChoiceStartsOnAutosRomAndKeepsIt() = runBlocking {
        roms.iigsRoms = setOf(IigsRom.ROM_01)
        boot.bootGame(game("Gate.2mg", iigs = true))
        assertNull("AUTO: either ROM will do", roms.romsAsked.last())
        assertEquals(IigsRom.ROM_01, engine.lastStart?.romChoice)
        // Its saves and RESET use the ROM it started on, whatever is added later.
        assertEquals(IigsRom.ROM_01, machine.romChoice)
    }

    @Test
    fun aChosenRomThatIsntThereOpensRomSetupSayingSo() = runBlocking {
        roms.iigsRoms = setOf(IigsRom.ROM_03)
        boot.bootGame(game("Alien Mind.2mg", iigs = true, rom = IigsRom.ROM_01))
        assertFalse(machine.alive)
        assertEquals(listOf("This game runs on IIgs ROM 01. Missing: AppleIIgs_ROM01.rom"), roms.setups)
    }

    @Test
    fun aMissingChosenRomChangesNothingWhenTheModelWouldSwitch() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootFromDrives()
        roms.iigsRoms = setOf(IigsRom.ROM_03)
        boot.bootGame(game("Alien Mind.2mg", iigs = true, rom = IigsRom.ROM_01))
        assertTrue("no model switch", models.isEmpty())
        assertTrue("the Apple II game still runs", machine.alive)
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertEquals(listOf("This game runs on IIgs ROM 01. Missing: AppleIIgs_ROM01.rom"), roms.setups)
    }

    @Test
    fun aDiskGoneFromTheFolderChangesNothingWhenTheModelWouldSwitch() = runBlocking {
        drives.insert(D1, "Karateka.dsk")
        boot.bootFromDrives()
        val before = running.current
        boot.bootGame(game("Gate.2mg", iigs = true).copy(uri = "content://games/Gone.2mg"))
        assertTrue("no model switch", models.isEmpty())
        assertTrue("the Apple II game still runs", machine.alive)
        assertEquals(before, running.current)
        assertEquals("Karateka.dsk", drives.fileName(D1))
        assertTrue(dialog.current.startsWith("Gate.2mg isn't in the folder any more."))
    }

    @Test
    fun aRestartKeepsTheRomTheGameRunsOn() = runBlocking {
        boot.bootGame(game("Alien Mind.2mg", iigs = true, rom = IigsRom.ROM_01))
        engine.lastStart = null
        boot.restart()
        assertEquals(IigsRom.ROM_01, engine.lastStart?.romChoice)
        assertEquals(IigsRom.ROM_01, machine.romChoice)
    }

    /** RESET starts what's in the drives on the ROM the machine is on, whatever AUTO would pick now. */
    @Test
    fun aResetStaysOnTheRomTheMachineIsOn() = runBlocking {
        machineUi.update { it.copy(model = AppleModel.IIGS) }
        roms.iigsRoms = setOf(IigsRom.ROM_01)
        boot.bootFromDrives()
        roms.iigsRoms = setOf(IigsRom.ROM_01, IigsRom.ROM_03)
        drives.insert(D1, "Other.2mg")
        boot.bootForReset(ResetAction.RESTART)
        assertEquals(IigsRom.ROM_01, engine.lastStart?.romChoice)
    }

    @Test
    fun anAppleIIStartHasNoIigsRom() = runBlocking {
        boot.bootGame(game("Karateka.dsk", rom = IigsRom.ROM_01))
        assertNull(roms.romsAsked.last())
        assertNull(engine.lastStart?.romChoice)
        assertNull(machine.romChoice)
    }

    @Test
    fun aModelWithoutItsRomsIsNotSwitchedTo() = runBlocking {
        roms.missingOne()
        assertFalse(boot.switchModel(AppleModel.II, withMedia = emptySet()))
        assertTrue(models.isEmpty())
        assertTrue(roms.setups.single().startsWith("The II requires: "))
    }

    @Test
    fun theSettingsAreReadBackOnlyAfterASaveStateLoads() = runBlocking {
        // A load can change what the machine has (the IIgs Mockingboard):
        // SYS > AUDIO reads it in onStarted, so that must come after afterInit.
        var startsAtLoad = -1
        boot.start(null, romChoice = null, afterInit = { startsAtLoad = rig.starts; emptyList() })
        assertEquals("onStarted hadn't run when the state loaded", 0, startsAtLoad)
        assertEquals(1, rig.starts)
    }

    @Test
    fun choosingAModelRestartsOnlyARunningMachine() = runBlocking {
        boot.chooseModel(AppleModel.II)
        assertEquals(listOf(AppleModel.II), models)
        assertEquals("nothing was running", 0, rig.starts)
        boot.bootDrives(null, romChoice = null)
        boot.chooseModel(AppleModel.II)
        assertEquals("already the model: nothing to do", 1, rig.starts)
        boot.chooseModel(AppleModel.IIGS)
        assertEquals(listOf(AppleModel.II, AppleModel.IIGS), models)
        assertEquals(2, rig.starts)
        assertTrue(machine.alive)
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
