package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Machine operations started from the screen: each runs in [scope], in
 * [MachineController.exclusive], one at a time and in the order started.
 */
class MachineJobs(private val machine: MachineController, private val scope: CoroutineScope) {

    fun launch(block: suspend () -> Unit): Job =
        scope.launch { machine.exclusive { block() } }

    /**
     * Like [launch], with the machine held paused from now (not from when the
     * operation gets its turn) until it ends or is cancelled, even before
     * starting: e.g. saving as the app leaves.
     */
    fun launchHeld(block: suspend () -> Unit): Job {
        machine.hold()
        return launch(block).apply { invokeOnCompletion { machine.release() } }
    }
}
