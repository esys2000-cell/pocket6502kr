package com.pocket6502.core

/**
 * The IIgs System disk on screen (IIGS_DESIGN.md section 7): the disk
 * browser's GS/OS row (choose, eject, "gone from the folder") and the
 * question asked when a game needs GS/OS. What a disk is and putting it in
 * D1 is [IigsSystemDiskStarter]'s; this is what the user sees of it
 * ([EmulatorUiState.iigsSystemDisk], `iigsSystemDiskMissing`, `iigsSystemDiskQuestion`).
 */
class SystemDiskScreen(
    private val ui: UiFeedback,
    private val starter: IigsSystemDiskStarter,
    private val machine: MachineController,
    private val boot: MachineBoot
) {
    /** The System disk question was answered (either way): the game goes on as it started. */
    fun dismissQuestion() {
        ui.update { it.copy(iigsSystemDiskQuestion = null) }
    }

    /**
     * The disk browser picked [uri] as the System disk: kept if it starts
     * GS/OS. A IIgs game waiting for it (it needs GS/OS and started alone)
     * then starts again, with it. Inside [MachineController.exclusive].
     */
    suspend fun choose(uri: String, name: String, folderPath: String?) {
        when (starter.choose(uri, name, folderPath)) {
            IigsSystemDiskStarter.Choice.CHOSEN -> {
                ui.update { it.copy(iigsSystemDisk = starter.chosen, iigsSystemDiskMissing = false) }
                ui.notice("IIgs System disk: $name")
                if (machine.alive && ui.current.appleModel == AppleModel.IIGS && starter.gameNeedsIt()) {
                    boot.bootDrives(boot.gameFromDrives())?.let(ui::report)
                }
            }
            IigsSystemDiskStarter.Choice.NOT_GSOS -> ui.report(
                "$name doesn't start GS/OS, so it can't be the IIgs System disk.\n" +
                    "Choose a GS/OS system disk, such as System 6.0.1."
            )
            IigsSystemDiskStarter.Choice.UNAVAILABLE -> ui.report(DiskOperations.unavailableMessage(name))
        }
    }

    /** The GS/OS row's eject: no System disk any more. */
    fun clear() {
        starter.clear()
        ui.update { it.copy(iigsSystemDisk = null, iigsSystemDiskMissing = false) }
    }

    /** The disk browser opened: says if the chosen System disk has gone since. */
    suspend fun checkStillThere() {
        val ref = starter.chosen ?: return
        val missing = !starter.chosenIsThere()
        // Chosen again (or cleared) while this looked: that answer is newer.
        if (starter.chosen == ref) ui.update { it.copy(iigsSystemDiskMissing = missing) }
    }
}
