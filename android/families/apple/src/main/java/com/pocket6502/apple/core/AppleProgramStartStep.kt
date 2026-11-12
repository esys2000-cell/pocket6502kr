package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.media.Drives
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * START A PROGRAM's [StartStep] on AppleWin's models (KEGS has no START A
 * PROGRAM): makes an [AppleStart.Requested] ready. A binary file on a disk
 * that doesn't boot DOS 3.3 is read here from D1's working copy, to start
 * without DOS ([AutoStart.withoutDos]).
 */
class AppleProgramStartStep(
    private val drives: Drives,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : StartStep {

    override fun appliesTo(model: MachineModel) = model != AppleModel.IIGS

    override suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?): StartStep.Prepared =
        when (val start = AppleStart.of(familyStart)) {
            null, is AppleStart.Ready -> StartStep.Prepared(start)
            is AppleStart.Requested -> {
                val disk = drives.workingCopy(AppleSlots.D1.id)
                StartStep.Prepared(AppleStart.Ready(start.target, withContext(io) { AutoStart.withoutDos(disk, start.target) }))
            }
        }
}
