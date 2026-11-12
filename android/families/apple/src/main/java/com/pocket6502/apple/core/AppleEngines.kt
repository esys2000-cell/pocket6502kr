package com.pocket6502.apple.core

import com.rainbowdev.pocket.core.Engine
import com.rainbowdev.pocket.core.EngineStart
import com.rainbowdev.pocket.core.EngineStartResult
import com.rainbowdev.pocket.core.EngineSwitch
import com.rainbowdev.pocket.core.MachineModel

/**
 * An Apple engine that reads the Apple's own start (AppleWin, for START A
 * PROGRAM): it gets it typed and [AppleStart.Ready], the step before every
 * boot ([AppleProgramStartStep]) having made it so.
 */
interface AppleEngine : Engine {
    fun start(start: EngineStart, program: AppleStart.Ready?): EngineStartResult

    override fun start(start: EngineStart): EngineStartResult = start(
        start,
        when (val apple = AppleStart.of(start.familyStart)) {
            null -> null
            is AppleStart.Ready -> apple
            is AppleStart.Requested -> throw IllegalStateException("START A PROGRAM reached the engine before its start step")
        }
    )
}

/** Which engine runs which Apple: [kegs] the IIgs, AppleWin the rest (IIGS_DESIGN.md). */
class AppleEngines(private val kegs: KegsBridge) {
    fun engineFor(model: MachineModel): Engine = if (model == AppleModel.IIGS) kegs else AppleWinBridge

    /**
     * The app's engine. Calls before the first start go to AppleWin, as before
     * the IIgs existed: [kegs] (and libkegs.so) is only touched once the
     * IIgs is chosen, to start it or for its speed limits.
     */
    fun switch(): Engine = EngineSwitch(::engineFor, first = AppleWinBridge)
}
