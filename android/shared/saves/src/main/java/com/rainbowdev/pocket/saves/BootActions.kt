package com.rainbowdev.pocket.saves

import com.rainbowdev.pocket.core.MachineJobs
import com.rainbowdev.pocket.core.MachineModel
import com.rainbowdev.pocket.core.MachineSettingsUi
import com.rainbowdev.pocket.core.ResetAction
import com.rainbowdev.pocket.core.UiFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the screen's taps start a machine with: RESET, SYS → MODEL, a sound
 * card switched, BOOT on a game card. Each queues a [MachineBoot] operation
 * ([MachineJobs]); taps faster than the machine starts are folded together.
 */
class BootActions(
    private val boot: MachineBoot,
    private val settings: MachineSettingsUi,
    private val ui: UiFeedback,
    private val jobs: MachineJobs,
    private val scope: CoroutineScope,
    /** Switches the running machine off as SYS → POWER OFF does ([GameSaves.powerOff]): before SYS → MODEL changes it. */
    private val powerOff: suspend () -> Unit
) {
    /** A boot is queued or running: further RESET taps while not running are ignored. */
    @Volatile
    private var bootQueued = false

    /** The most recent model the user picked; older queued switches are skipped. */
    @Volatile
    private var requestedModel: MachineModel? = null

    fun resetOrBoot() {
        val action = boot.resetAction()
        if (action == ResetAction.WARM_RESET) {
            scope.launch { boot.warmReset() }
            return
        }
        // A fast double tap must not boot twice.
        if (bootQueued) return
        bootQueued = true
        jobs.launch {
            try {
                boot.bootForReset(action)
            } finally {
                bootQueued = false
            }
        }
    }

    /** SYS → MODEL ([MachineBoot.chooseModel]): the new model is left switched off. */
    fun selectModel(model: MachineModel) {
        // Taps queue up in order; only the latest pick is applied, so a quick
        // A -> B -> A ends on A.
        requestedModel = model
        jobs.launch {
            if (requestedModel != model) return@launch
            boot.chooseModel(model, powerOff)
        }
    }

    /** SYS → AUDIO: a switched sound card in or out; the machine restarts to take it. */
    fun switchSoundCard(on: Boolean) {
        jobs.launch {
            if (settings.switchSoundCard(on)) ui.report(boot.restart())
        }
    }

    /** BOOT on a game card (see [MachineBoot.bootGame]). */
    fun bootGame(request: GameBoot) {
        jobs.launch { boot.bootGame(request) }
    }
}
