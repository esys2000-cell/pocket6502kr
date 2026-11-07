package com.pocket6502.core

import com.pocket6502.disk.DiskSlotManager
import com.pocket6502.roms.IigsRom
import com.pocket6502.roms.RomCatalog
import com.pocket6502.roms.RomStatus
import com.pocket6502.roms.RomValidationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import java.util.concurrent.Executors

/** The ROM side of a boot, answering as told and noting what ROM setup was asked to show. */
class FakeBootRoms : BootRoms {
    var canBoot = true
    var warning: String? = null
    var missing = emptyList<RomStatus>()
    /** The IIgs ROMs in the ROM folder. */
    var iigsRoms: Set<IigsRom> = IigsRom.entries.toSet()
    /** Each [missing] check's IIgs ROM (null: either). */
    val romsAsked = mutableListOf<IigsRom?>()
    val setups = mutableListOf<String>()

    /** Makes one ROM missing. */
    fun missingOne(): RomStatus = RomStatus(RomCatalog.specs.first(), RomValidationState.MISSING).also { missing = listOf(it) }

    override suspend fun beforeBoot(modelId: Int, hardDisk: Boolean) = RomSetup.BootCheck(canBoot, warning)
    override fun missing(modelId: Int, hardDisk: Boolean, iigsRom: IigsRom?): List<RomStatus> {
        romsAsked += iigsRom
        // A chosen IIgs ROM that isn't in the folder is missing, as RomCatalog says.
        val chosenMissing = iigsRom?.takeIf { it !in iigsRoms }
            ?.let { RomStatus(RomCatalog.find(it.fileName)!!, RomValidationState.MISSING) }
        return missing + listOfNotNull(chosenMissing)
    }
    override fun iigsRoms() = iigsRoms
    override fun showSetup(message: String) { setups += message }
    override fun directoryFor(modelId: Int): String? = null
}

/**
 * The machine as the ViewModel wires it (drives, disks, boot) on fakes: a
 * [FakeMachineBridge] on its own control thread, [FakeDrives] and
 * [FakeBootRoms]. File work runs in place. [close] it after each test.
 */
class MachineRig : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }
    private val pollScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val bridge = FakeMachineBridge()
    val machine = MachineController(bridge, executor.asCoroutineDispatcher())
    val drives = FakeDrives()
    val ui = UiFeedback(EmulatorUiState(speedPresets = listOf(100, 200)))
    val display = DriveDisplay(drives, ui) { machine.alive }
    val roms = FakeBootRoms()
    val disks = DiskOperations(machine, drives, ui, display, roms, AppLog.NONE, Dispatchers.Unconfined)

    /** What the IIgs System disk step does next, how often it ran, and the drive it says the game is in. */
    var systemDisk: IigsSystemDiskStarter.Prepared = IigsSystemDiskStarter.Prepared.Nothing
    var systemDiskSteps = 0
    var gameDrive = DiskSlotManager.DRIVE_1
    /** Models made current, in order. */
    val models = mutableListOf<AppleModel>()
    val useModel: (AppleModel) -> Unit = { model -> models += model; ui.update { it.copy(appleModel = model) } }
    var starts = 0

    val boot = MachineBoot(
        machine, drives, disks, ui, display,
        MachinePolls(bridge, pollScope, { false }, {}, {}, AppLog.NONE),
        roms,
        systemDisk = object : SystemDiskStep {
            override suspend fun prepareStart() = systemDisk.also { systemDiskSteps++ }
            override fun gameDrive() = gameDrive
        },
        useModel = useModel,
        capsLock = { true },
        onStarted = { starts++ },
        io = Dispatchers.Unconfined
    )

    /** A file in the user's disk folder. */
    fun userFile(name: String) = "content://games/$name".also { drives.userFiles += it }

    override fun close() {
        pollScope.cancel()
        executor.shutdown()
    }
}
