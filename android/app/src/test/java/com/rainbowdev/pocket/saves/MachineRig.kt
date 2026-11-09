package com.rainbowdev.pocket.saves

import com.pocket6502.core.AppleModel
import com.pocket6502.core.AppleRoms
import com.pocket6502.core.IigsRom
import com.pocket6502.core.appleMachineUi
import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.BootRoms
import com.rainbowdev.pocket.core.FakeEngine
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachinePolls
import com.rainbowdev.pocket.core.RomCheck
import com.rainbowdev.pocket.core.RomChoice
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.media.D1
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.media.DriveDisplay
import com.rainbowdev.pocket.media.DrivesUi
import com.rainbowdev.pocket.media.FakeDrives
import com.rainbowdev.pocket.roms.RomSetup
import com.rainbowdev.pocket.roms.RomStatus
import com.rainbowdev.pocket.roms.RomValidationState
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
    /** Each [ensure] check's ROM choice (null: any). */
    val romsAsked = mutableListOf<RomChoice?>()
    val setups = mutableListOf<String>()

    /** Makes one ROM missing. */
    fun missingOne(): RomStatus = RomStatus(AppleRoms.catalog.specs.first(), RomValidationState.MISSING).also { missing = listOf(it) }

    override suspend fun beforeBoot(model: MachineModel, withMedia: Set<SlotId>) = RomCheck(canBoot, warning)
    override fun ensure(model: MachineModel, withMedia: Set<SlotId>, choice: RomChoice?, why: String): Boolean {
        romsAsked += choice
        // A chosen ROM that isn't in the folder is missing, as RomCatalog says.
        val chosenMissing = choice?.takeIf { it !in iigsRoms }
            ?.let { RomStatus(AppleRoms.catalog.specOf(it), RomValidationState.MISSING) }
        val all = missing + listOfNotNull(chosenMissing)
        if (all.isNotEmpty()) showSetup(RomSetup.missingMessage(why, all))
        return all.isEmpty()
    }
    override fun needsFirmware(model: MachineModel, slot: SlotId) = slot in AppleRoms.catalog.firmwareSlots(model)
    override fun choicesFor(model: MachineModel) = AppleRoms.catalog.choicesFor(model)
    override fun autoChoice(model: MachineModel) = choicesFor(model).firstOrNull { it in iigsRoms }
    override fun showSetup(message: String) { setups += message }
    override fun directoryFor(model: MachineModel): String? = null
}

/**
 * The machine as the ViewModel wires it (drives, disks, boot) on fakes: a
 * [FakeEngine] on its own control thread, [FakeDrives] and
 * [FakeBootRoms]. File work runs in place. [close] it after each test.
 */
class MachineRig : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "EmulatorControl") }
    private val pollScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val engine = FakeEngine()
    val machine = MachineController(engine, executor.asCoroutineDispatcher())
    val drives = FakeDrives()
    val machineUi = ScreenPart.of(appleMachineUi().copy(speedPresets = listOf(100, 200)))
    val drivesUi = ScreenPart.of(DrivesUi())
    val running = ScreenPart.of<RunningGame?>(null)
    val session = ScreenPart.of(SessionUi())
    /** The error dialog's text ([UiFeedback.report]). */
    val dialog = ScreenPart.of("")
    val ui = UiFeedback(dialog)
    val display = DriveDisplay(drives, drivesUi) { machine.alive }
    val roms = FakeBootRoms()
    val disks = DiskOperations(machine, drives, { machineUi.current.model }, ui, display, roms, AppLog.NONE, Dispatchers.Unconfined)

    /** What the IIgs System disk step does next, how often it ran, and the drive it says the game is in. */
    /** What the IIgs's start step says, how often it ran, and where it says the game is. */
    var stepWarnings = emptyList<String>()
    var stepRuns = 0
    var gameDrive = D1
    /** Models made current, in order. */
    val models = mutableListOf<MachineModel>()
    val useModel: (MachineModel) -> Unit = { model -> models += model; machineUi.update { it.copy(model = model) } }
    var starts = 0

    val boot = MachineBoot(
        machine, drives, disks, machineUi, running, session, ui, display,
        MachinePolls(engine, pollScope, { false }, {}, {}, AppLog.NONE),
        roms,
        startSteps = listOf(object : GameSlotStep {
            override fun appliesTo(model: MachineModel) = model == AppleModel.IIGS
            override suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?): StartStep.Prepared {
                stepRuns++
                return StartStep.Prepared(familyStart, stepWarnings)
            }
            override fun gameSlot(model: MachineModel) = gameDrive
        }),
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
