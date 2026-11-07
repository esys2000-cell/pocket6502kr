package com.pocket6502.core

/** The IIgs System disk in the drives ([IigsSystemDiskStarter]). */
interface IigsSystemDiskDrives {
    /** Before a IIgs start: the System disk goes in D1 when the game needs it. */
    suspend fun prepareStart(): IigsSystemDiskStarter.Prepared
    /** The floppy drive the IIgs's game is in: D2 once [prepareStart] put the System disk in D1, else D1. */
    fun gameDrive(): SlotId
}

/**
 * The IIgs's [StartStep]: a game that can't start itself gets the System
 * disk in D1 ([IigsSystemDiskStarter]), and the screen hears how it went
 * (`iigsSystemDiskMissing`, `iigsSystemDiskQuestion`, the notice).
 */
class IigsSystemDiskStep(
    private val drives: IigsSystemDiskDrives,
    private val ui: UiFeedback,
    private val display: DriveDisplay
) : StartStep {

    override suspend fun beforeStart(model: MachineModel): List<String> {
        if (model != AppleModel.IIGS) return emptyList()
        val prepared = drives.prepareStart()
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
        return listOfNotNull(prepared.message)
    }

    override fun gameSlot(model: MachineModel): SlotId? =
        if (model == AppleModel.IIGS) drives.gameDrive() else null
}
