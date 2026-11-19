package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

/**
 * What the keys' fronts show while nothing runs: the chosen model's as it
 * switches on ([PowerOnFronts]), from the ROMs its next start reads. Once
 * the machine runs, its own keyboard's take over ([KeyboardNow.fronts]).
 */
class PowerOnKeys(
    private val shown: ScreenPart<KeyFronts>,
    private val fronts: PowerOnFronts,
    private val roms: BootRoms,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Keeps the fronts the [chosen] model's, read again whenever it or the
     * ROM list ([roms]: any value whose change means the ROMs changed) does,
     * until [scope] ends. Each read is given to [queue], which runs it
     * inside [MachineController.exclusive] (the screen's `MachineJobs.launch`).
     */
    fun follow(scope: CoroutineScope, chosen: Flow<MachineModel>, roms: Flow<Any?>, queue: (suspend () -> Unit) -> Unit) {
        combine(chosen, roms) { model, list -> model to list }
            .distinctUntilChanged()
            .onEach { (model, _) -> queue { read(model) } }
            .launchIn(scope)
    }

    /**
     * Shows [model]'s, read from its ROMs as they are now. Inside
     * [MachineController.exclusive]: a ROM import rewrites the files it reads.
     */
    suspend fun read(model: MachineModel) {
        val read = withContext(io) { fronts.read(model, roms.directoryFor(model)) }
        shown.update { read }
    }
}
