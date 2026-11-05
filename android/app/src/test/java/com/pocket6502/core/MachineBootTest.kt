package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_1
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_2
import com.pocket6502.disk.DiskSlotManager.Companion.DRIVE_HD
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors

class MachineBootTest {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }
    private val bridge = FakeMachineBridge()
    private val machine = MachineController(bridge, executor.asCoroutineDispatcher())
    private val drives = FakeDrives()
    private val ui = UiFeedback(EmulatorUiState())
    private val display = DriveDisplay(drives, ui) { machine.alive }
    private val pollScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val polls = MachinePolls(bridge, pollScope, { false }, {}, {}, AppLog.NONE)
    private val disks = DiskOperations(machine, drives, ui, display, { true }, AppLog.NONE, Dispatchers.Unconfined)

    /** What the fake ROM side was asked and answers. */
    private val roms = object : BootRoms {
        var canBoot = true
        var warning: String? = null
        var missing = emptyList<RomStatus>()
        val setups = mutableListOf<String>()
        override suspend fun beforeBoot(modelId: Int, hardDisk: Boolean) = RomSetup.BootCheck(canBoot, warning)
        override fun missing(modelId: Int, hardDisk: Boolean) = missing
        override fun showSetup(message: String) { setups += message }
        override fun directoryFor(modelId: Int): String? = null
    }

    private var prepared: IigsSystemDiskStarter.Prepared = IigsSystemDiskStarter.Prepared.Nothing
    private val models = mutableListOf<AppleModel>()
    private var started = 0

    private val boot = MachineBoot(
        machine, drives, disks, ui, display, polls, roms,
        systemDisk = { prepared },
        useModel = { model -> models += model; ui.update { it.copy(appleModel = model) } },
        capsLock = { true },
        onStarted = { started++ },
        io = Dispatchers.Unconfined
    )

    @After
    fun tearDown() {
        pollScope.cancel()
        executor.shutdown()
    }

    private fun userFile(name: String) = "content://games/$name".also { drives.userFiles += it }

    private fun game(name: String, keep: Set<Int> = emptySet(), hardDisk: Boolean = false, iigs: Boolean = false) =
        GameBoot(userFile(name), name, "Games/$name", hardDisk, keep, name.substringBefore('.'), setOf(name), iigs)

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
        assertEquals(1, started)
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
        val spec = RomCatalog.specs.first()
        roms.missing = listOf(RomStatus(spec, RomValidationState.MISSING))
        boot.start(null)
        assertFalse(machine.alive)
        assertEquals(listOf("Missing required ROMs: ${spec.canonicalName}"), roms.setups)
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
        prepared = IigsSystemDiskStarter.Prepared.Failed("System 6.0.1.po", "Gate")
        val warnings = boot.boot(null)
        assertEquals(listOf("Couldn't put the IIgs System disk (System 6.0.1.po) in D1, so Gate started without it."), warnings)
        // A save state starts its own drives: no System disk step.
        assertEquals(emptyList<String>(), boot.start(null))
    }

    @Test
    fun aSystemDiskQuestionIsAskedAndTheMissingDiskNoted() = runBlocking {
        ui.update { it.copy(appleModel = AppleModel.IIGS) }
        prepared = IigsSystemDiskStarter.Prepared.Missing("System.po", "Gate")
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
        roms.missing = listOf(RomStatus(RomCatalog.specs.first(), RomValidationState.MISSING))
        assertFalse(boot.switchModel(AppleModel.II, hardDisk = false))
        assertTrue(models.isEmpty())
        assertTrue(roms.setups.single().startsWith("The II requires: "))
    }

    @Test
    fun resetStartsWhatIsInTheDrives() = runBlocking {
        assertEquals(ResetAction.COLD_BOOT, boot.resetAction())
        drives.insert(DRIVE_1, "Karateka.dsk")
        boot.bootForReset(restart = false)
        assertEquals(ResetAction.WARM_RESET, boot.resetAction())
        drives.insert(DRIVE_1, "Lode Runner.dsk")
        boot.warmReset()
        assertEquals("Lode Runner.dsk", ui.current.runningGame?.bootDisk)
        // A start already made by something else isn't made again.
        bridge.calls.clear()
        boot.bootForReset(restart = false)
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
