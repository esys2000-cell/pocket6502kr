package com.pocket6502.core

/**
 * The IIgs's [StartStep]: a game that can't start itself gets the System
 * disk in D1 ([IigsSystemDiskStarter]), and the screen hears how it went
 * (`iigsSystemDiskMissing`, `iigsSystemDiskQuestion`, the notice).
 */
class IigsSystemDiskStep(
    private val starter: IigsSystemDiskStarter,
    private val ui: UiFeedback,
    private val display: DriveDisplay
) : GameSlotStep {

    override fun appliesTo(model: MachineModel) = model == AppleModel.IIGS

    override suspend fun beforeStart(model: MachineModel, familyStart: FamilyStart?): StartStep.Prepared {
        val prepared = starter.prepareStart()
        // Only a start that used the System disk learns whether it's there.
        when (prepared) {
            is IigsSystemDiskStarter.Prepared.Missing -> ui.update { it.copy(iigsSystemDiskMissing = true) }
            IigsSystemDiskStarter.Prepared.Moved -> {
                ui.update { it.copy(iigsSystemDiskMissing = false) }
                display.disksChanged()
            }
            else -> Unit
        }
        prepared.question?.let { q -> ui.update { it.copy(iigsSystemDiskQuestion = q) } }
        prepared.notice?.let { ui.notice(it, long = true) }
        return StartStep.Prepared(familyStart, listOfNotNull(prepared.message))
    }

    override fun gameSlot(model: MachineModel): SlotId = starter.gameDrive()
}
