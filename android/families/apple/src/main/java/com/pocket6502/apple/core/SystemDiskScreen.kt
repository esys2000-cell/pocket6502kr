package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.UiFeedback
import com.rainbowdev.pocket.media.DiskOperations
import com.rainbowdev.pocket.saves.MachineBoot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the user sees of the IIgs System disk: the [disk] chosen (null:
 * none), whether it was [missing] when last looked for (renamed, moved or
 * deleted), and the [question] a game that needs GS/OS asks (CHOOSE DISK /
 * START WITHOUT).
 */
data class SystemDiskUi(
    val disk: IigsSystemDisk.Ref? = null,
    val missing: Boolean = false,
    val question: String? = null
)

/**
 * The IIgs System disk on screen (IIGS_DESIGN.md section 7): the disk
 * browser's GS/OS row (choose, eject, "gone from the folder") and the
 * question asked when a game needs GS/OS ([state], drawn by `AppleScreens`).
 * What a disk is and putting it in D1 is [IigsSystemDiskStarter]'s.
 * [startAgain] starts the machine again from its drives: the warnings to
 * show, or null when the ROMs stopped it ([MachineBoot.bootFromDrives]).
 */
class SystemDiskScreen(
    private val ui: UiFeedback,
    private val currentModel: () -> MachineModel,
    private val starter: IigsSystemDiskStarter,
    private val machine: MachineController,
    private val startAgain: suspend () -> List<String>?
) {
    private val _state = MutableStateFlow(SystemDiskUi(disk = starter.chosen))
    val state: StateFlow<SystemDiskUi> = _state.asStateFlow()

    /**
     * A IIgs start prepared the System disk ([IigsSystemDiskStep]): only a
     * start that used it learns whether it's there, and it may ask for it.
     */
    fun started(prepared: IigsSystemDiskStarter.Prepared) {
        _state.update { now ->
            now.copy(
                missing = when (prepared) {
                    is IigsSystemDiskStarter.Prepared.Missing -> true
                    IigsSystemDiskStarter.Prepared.Moved -> false
                    else -> now.missing
                },
                question = prepared.question ?: now.question
            )
        }
    }

    /** The System disk question was answered (either way): the game goes on as it started. */
    fun dismissQuestion() {
        _state.update { it.copy(question = null) }
    }

    /**
     * The disk browser picked [uri] as the System disk: kept if it starts
     * GS/OS. A IIgs game waiting for it (it needs GS/OS and started alone)
     * then starts again, with it. Inside [MachineController.exclusive].
     */
    suspend fun choose(uri: String, name: String, folderPath: String?) {
        when (starter.choose(uri, name, folderPath)) {
            IigsSystemDiskStarter.Choice.CHOSEN -> {
                _state.update { it.copy(disk = starter.chosen, missing = false) }
                ui.notice("IIgs System disk: $name")
                if (machine.alive && currentModel() == AppleModel.IIGS && starter.gameNeedsIt()) {
                    startAgain()?.let(ui::report)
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
        _state.update { it.copy(disk = null, missing = false) }
    }

    /** The disk browser's drives are showing: says if the chosen System disk has gone since. */
    suspend fun checkStillThere() {
        val ref = starter.chosen ?: return
        val missing = !starter.chosenIsThere()
        // Chosen again (or cleared) while this looked: that answer is newer.
        if (starter.chosen == ref) _state.update { it.copy(missing = missing) }
    }
}
