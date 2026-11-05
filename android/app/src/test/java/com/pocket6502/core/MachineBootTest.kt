package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_2
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_HD
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MachineBootTest {
    private val rig = MachineRig()
    private val bridge = rig.bridge
    private val machine = rig.machine
    private val drives = rig.drives
    private val ui = rig.ui
    private val roms = rig.roms
    private val models = rig.models
    private val boot = rig.boot

    @After
    fun tearDown() = rig.close()

    private fun game(name: String, keep: Set<Int> = emptySet(), hardDisk: Boolean = false, iigs: Boolean = false) =
        GameBoot(rig.userFile(name), name, "Games/$name", hardDisk, keep, name.substringBefore('.'), setOf(name), iigs)

    @Test
    fun aColdBootStartsTheDrivesWithTheKeptWriteProtect() = runBlocking {
        drives.insert(DRIVE_1, "Karateka.dsk", "Games/Karateka.dsk")
        drives.insert(DRIVE_2, "Data.dsk")
        drives.setWriteProtected(DRIVE_2, true)
        assertEquals(emptyList<String>(), boot.bootDrives(boot.gameFromDrives()))
        assertTrue(machine.alive)
        assertTrue(ui.current.emuRunning)
        assertEquals("Karateka.dsk", ui.current.runningGame?.bootDisk)
        assertTrue("protect 2 true" in bridge.calls)
        assertEquals(1, rig.starts)
    }

    @Test
    fun theRomsStopABootBeforeAnythingStarts() = runBlocking {
        roms.canBoot = false
        assertNull(boot.bootDrives(null))
        assertFalse(machine.alive)
        assertTrue(bridge.calls.isEmpty())
    }

    @Test
    fun missingRomsOpenRomSetupInsteadOfStarting() = runBlocking {
        val rom = roms.missingOne()
        boot.start(null)
        assertFalse(machine.alive)
        assertEquals(listOf("Missing required ROMs: ${rom.spec.canonicalName}"), roms.setups)
    }

    @Test
    fun aFailedStartSaysWhy() = runBlocking {
        bridge.initResult = -1
        bridge.lastError = "bad disk image"
        boot.start(null)
        assertFalse(ui.current.emuRunning)
        assertEquals("Emulator initialization failed: bad disk image", ui.current.errorMsg)
    }

    @Test
    fun theIigsSystemDiskStepRunsBeforeAIigsBootOnly() = runBlocking {
        ui.update { it.copy(appleModel = AppleModel.IIGS) }
        rig.systemDisk = IigsSystemDiskStarter.Prepared.Failed("System 6.0.1.po", "Gate")
        val warnings = boot.boot(null)
        assertEquals(listOf("Couldn't put the IIgs System disk (System 6.0.1.po) in D1, so Gate started without it."), warnings)
        // A save state starts its own drives: no System disk step.
        assertEquals(emptyList<String>(), boot.start(null))
    }

    @Test
    fun aSystemDiskQuestionIsAskedAndTheMissingDiskNoted() = runBlocking {
        ui.update { it.copy(appleModel = AppleModel.IIGS) }
        rig.systemDisk = IigsSystemDiskStarter.Prepared.Missing("System.po", "Gate")
        boot.boot(null)
        assertTrue(ui.current.iigsSystemDiskMissing)
        assertTrue(ui.current.iigsSystemDiskQuestion!!.startsWith("Gate needs GS/OS"))
    }

    @Test
    fun bootingAFloppyGameResetsAndTakesOutOtherGamesDisks() = runBlocking {
        drives.insert(DRIVE_1, "Old.dsk")
        boot.bootDrives(null)
        drives.insert(DRIVE_2, "Other.dsk")
        bridge.calls.clear()
        boot.bootGame(game("Karateka.dsk"))
        assertFalse(drives.hasDisk(DRIVE_2))
        assertEquals("Karateka.dsk", drives.fileName(DRIVE_1))
        assertEquals(listOf("eject 1", "insert 1", "eject 2", "reset"), bridge.calls)
        assertEquals("Karateka", ui.current.runningGame?.title)
    }

    @Test
    fun bootingKeepsThisGamesOtherDisk() = runBlocking {
        drives.insert(DRIVE_2, "Ultima Side B.dsk")
        boot.bootGame(game("Ultima Side A.dsk", keep = setOf(DRIVE_2)))
        assertEquals("Ultima Side B.dsk", drives.fileName(DRIVE_2))
        assertTrue(machine.alive)
    }

    @Test
    fun takingAHardDiskOutRestartsTheMachine() = runBlocking {
        drives.insert(DRIVE_HD, "Total Replay.hdv")
        boot.bootDrives(null)
        bridge.calls.clear()
        boot.bootGame(game("Karateka.dsk"))
        assertFalse(drives.hasDisk(DRIVE_HD))
        assertTrue("reset" !in bridge.calls)
        assertTrue("stop" in bridge.calls && "init" in bridge.calls)
    }

    @Test
    fun aIigsGameSwitchesTheModelAndStartsANewMachine() = runBlocking {
        boot.bootGame(game("Gate.2mg", iigs = true))
        assertEquals(listOf(AppleModel.IIGS), models)
        assertTrue(machine.alive)
        assertEquals(AppleModel.IIGS.nativeId, ui.current.appleModel.nativeId)
    }

    @Test
    fun aModelWithoutItsRomsIsNotSwitchedTo() = runBlocking {
        roms.missingOne()
        assertFalse(boot.switchModel(AppleModel.II, hardDisk = false))
        assertTrue(models.isEmpty())
        assertTrue(roms.setups.single().startsWith("The II requires: "))
    }

    @Test
    fun theSettingsAreReadBackOnlyAfterASaveStateLoads() = runBlocking {
        // A load can change what the machine has (the IIgs Mockingboard):
        // SYS > AUDIO reads it in onStarted, so that must come after afterInit.
        var startsAtLoad = -1
        boot.start(null, afterInit = { startsAtLoad = rig.starts; emptyList() })
        assertEquals("onStarted hadn't run when the state loaded", 0, startsAtLoad)
        assertEquals(1, rig.starts)
    }

    @Test
    fun choosingAModelRestartsOnlyARunningMachine() = runBlocking {
        boot.chooseModel(AppleModel.II)
        assertEquals(listOf(AppleModel.II), models)
        assertEquals("nothing was running", 0, rig.starts)
        boot.bootDrives(null)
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
        drives.insert(DRIVE_1, "Karateka.dsk")
        boot.bootForReset(ResetAction.COLD_BOOT)
        assertEquals(ResetAction.WARM_RESET, boot.resetAction())
        drives.insert(DRIVE_1, "Lode Runner.dsk")
        boot.warmReset()
        assertEquals("Lode Runner.dsk", ui.current.runningGame?.bootDisk)
        // A start already made by something else isn't made again.
        bridge.calls.clear()
        boot.bootForReset(ResetAction.COLD_BOOT)
        assertTrue(bridge.calls.isEmpty())
    }

    @Test
    fun stopAndWriteBackReportsWhatCouldNotBeSaved() = runBlocking {
        drives.insert(DRIVE_1, "Data.dsk")
        boot.bootDrives(null)
        drives.writeBackResults[DRIVE_1] =
            com.pocket6502.disk.DiskSlotManager.WriteBackResult.Failed("Data.dsk", "folder gone")
        assertEquals(listOf("Couldn't save changes to Data.dsk: folder gone"), boot.stopAndWriteBack())
        assertFalse(machine.alive)
        assertNull(ui.current.runningGame)
    }
}
