package com.pocket6502.core

/** Which engine runs which Apple: KEGS the IIgs, AppleWin the rest (IIGS_DESIGN.md). */
object AppleEngines {
    fun engineFor(model: MachineModel): Engine = if (model == AppleModel.IIGS) KegsBridge else AppleWinBridge

    /**
     * The app's engine. Calls before the first start go to AppleWin, as before
     * the IIgs existed: [KegsBridge] (and libkegs.so) is only touched once the
     * IIgs is chosen, to start it or for its speed limits.
     */
    fun switch(): Engine = EngineSwitch(::engineFor, first = AppleWinBridge)
}
