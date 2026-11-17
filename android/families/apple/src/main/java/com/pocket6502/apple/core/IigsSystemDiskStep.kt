package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.FamilyStart
import com.rainbowdev.pocket.core.GameSlotStep
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.SlotId
import com.rainbowdev.pocket.core.StartStep
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.media.DriveDisplay

/**
 * The IIgs's [StartStep]: a game that can't start itself gets the System
 * disk in D1 ([IigsSystemDiskStarter]), and the screen hears how it went
 * ([SystemDiskScreen.started], the notice).
 */
class IigsSystemDiskStep(
    private val starter: IigsSystemDiskStarter,
    private val screen: SystemDiskScreen,
    private val ui: UiFeedback,
    private val display: DriveDisplay
) : GameSlotStep {

    override fun appliesTo(model: MachineModel) = model == AppleModel.IIGS

    override suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?): StartStep.Prepared {
        val prepared = starter.prepareStart()
        screen.started(prepared)
        if (prepared == IigsSystemDiskStarter.Prepared.Moved) display.disksChanged()
        prepared.notice?.let { ui.notice(it, long = true) }
        return StartStep.Prepared(familyStart, listOfNotNull(prepared.message))
    }

    override fun gameSlot(model: MachineModel): SlotId = starter.gameDrive()
}
