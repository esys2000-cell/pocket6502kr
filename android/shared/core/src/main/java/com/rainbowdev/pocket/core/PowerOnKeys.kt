package com.rainbowdev.pocket.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
     * Shows [model]'s, read from its ROMs as they are now. Inside
     * [MachineController.exclusive]: a ROM import rewrites the files it reads.
     */
    suspend fun read(model: MachineModel) {
        val read = withContext(io) { fronts.read(model, roms.directoryFor(model)) }
        shown.update { read }
    }
}
