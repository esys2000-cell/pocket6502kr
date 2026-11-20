package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.D1
import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachinePolls
import com.rainbowdev.pocket.core.MachineUi
import com.rainbowdev.pocket.core.MediaSlot
import com.rainbowdev.pocket.core.ModelUse
import com.rainbowdev.pocket.core.OrbModel
import com.rainbowdev.pocket.core.OrbSlots
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.orbMachineUi
import com.rainbowdev.pocket.core.switchedTo
import com.rainbowdev.pocket.media.DiskRig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * The machine as the ViewModel wires it (drives, disks, boot) on fakes:
 * media's [DiskRig] with the running game, the session and the boot, whose
 * one start step stands for the Grand's. [close] it after each test.
 */
class MachineRig(
    machineUi: MachineUi = orbMachineUi(),
    slots: List<MediaSlot> = OrbSlots.ALL
) : DiskRig(machineUi, slots) {
    private val pollScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val running = ScreenPart.of<RunningGame?>(null)
    val session = ScreenPart.of(SessionUi())

    /** What the Grand's start step says, how often it ran, and where it says the game is. */
    var stepWarnings = emptyList<String>()
    var stepRuns = 0
    var gameDrive = D1
    /** Models made current, in order, and whether each became its group's ([ModelUse]). */
    val models = mutableListOf<MachineModel>()
    val modelUses = mutableListOf<ModelUse>()
    val useModel: (MachineModel, ModelUse) -> Unit = { model, use ->
        models += model
        modelUses += use
        this.machineUi.update { it.switchedTo(model).let { ui -> if (use == ModelUse.GROUPS_FROM_NOW_ON) ui.copy(lastModels = ui.lastModels.using(model)) else ui } }
    }
    var starts = 0

    val boot = MachineBoot(
        machine, drives, disks, this.machineUi, running, session, ui, display,
        MachinePolls(engine, pollScope, { false }, {}, {}, {}, {}, AppLog.NONE),
        roms,
        startSteps = listOf(object : GameSlotStep {
            override fun appliesTo(model: MachineModel) = model == OrbModel.GRAND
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

    override fun close() {
        pollScope.cancel()
        super.close()
    }
}
