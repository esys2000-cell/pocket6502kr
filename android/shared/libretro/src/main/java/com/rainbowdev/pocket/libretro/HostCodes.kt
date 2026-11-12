package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.FastLoading
import com.rainbowdev.pocket.core.SaveStateResult

/**
 * The codes the host's calls return (engine_jni.c, through [ILibretroEngine]
 * on the phone): lr_host.h's lr_result, and engine_jni.c's own. Turned into
 * named results here, for every [EngineProcess] that calls the host.
 */
internal object HostCodes {
    const val OK = 0
    const val NO_CORE = 1
    const val NOT_A_CORE = 2
    const val UNREADABLE = 3
    const val REFUSED = 4
    const val ALREADY_LOADED = 5
    const val NO_SUCH_DISK = 6
    const val NO_FRAME_MEMORY = 100

    const val STATE_DONE = 0
    const val STATE_NO_FILE = 1
    const val STATE_REFUSED = 2
    const val STATE_NOT_WRITTEN = 3

    // runner.h's runner_fast_loading.
    private const val FAST_LOADING_NONE = 0
    private const val FAST_LOADING_FIRST = 1
    private const val FAST_LOADING_EVERY = 2

    /** [loads] as the host takes it. */
    fun fastLoading(loads: FastLoading): Int = when (loads) {
        FastLoading.OFF -> FAST_LOADING_NONE
        FastLoading.FIRST_LOAD -> FAST_LOADING_FIRST
        FastLoading.EVERY_LOAD -> FAST_LOADING_EVERY
    }

    /** A load's [code] as what went wrong; null when it loaded. */
    fun loadProblem(code: Int): LoadProblem? = when (code) {
        OK -> null
        NO_CORE -> LoadProblem.NO_CORE
        NOT_A_CORE -> LoadProblem.NOT_A_CORE
        UNREADABLE -> LoadProblem.UNREADABLE
        REFUSED -> LoadProblem.REFUSED
        NO_FRAME_MEMORY -> LoadProblem.NO_FRAME_MEMORY
        else -> error("the host answered a load with $code")
    }

    /** An insert's or eject's [code]; [message] is the host's last, asked for only when it refused. */
    fun mediaResult(code: Int, message: () -> String): MediaResult =
        if (code == OK) MediaResult.Done else MediaResult.Refused(message())

    /** A state save's or load's [code]; [message] as [mediaResult]'s. */
    fun stateResult(code: Int, message: () -> String): SaveStateResult = when (code) {
        STATE_DONE -> SaveStateResult.Done
        STATE_NO_FILE -> SaveStateResult.NoFile
        STATE_REFUSED -> SaveStateResult.Refused(message())
        STATE_NOT_WRITTEN -> SaveStateResult.NotWritten(message())
        else -> error("the host answered a state with $code")
    }
}
