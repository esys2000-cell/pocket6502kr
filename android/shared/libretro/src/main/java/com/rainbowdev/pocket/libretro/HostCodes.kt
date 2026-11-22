package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.SaveStateResult
import com.rainbowdev.pocket.core.TapeDeckNow
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeMotion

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
    // 5 and 6 never reach here: a process loads one game, and no call picks a disk by its number.
    const val NO_FRAME_MEMORY = 100
    /** pocket_libretro.h's POCKET_TAPE_EMPTY: no tape in the deck. */
    private const val TAPE_EMPTY = 5

    const val STATE_DONE = 0
    const val STATE_NO_FILE = 1
    const val STATE_REFUSED = 2
    const val STATE_NOT_WRITTEN = 3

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

    /** [key] as pocket_libretro.h's enum pocket_tape_key. */
    fun tapeKey(key: TapeKey): Int = when (key) {
        TapeKey.STOP -> 0
        TapeKey.PLAY -> 1
        TapeKey.FORWARD -> 2
        TapeKey.REWIND -> 3
        TapeKey.RESET_COUNTER -> 4
    }

    /** The host's tape deck read ([deck]: its enum pocket_tape_motion, then its counter); null for none, or no tape in it. */
    fun tapeDeck(deck: IntArray?): TapeDeckNow? {
        val (motion, counter) = deck ?: return null
        if (motion == TAPE_EMPTY) return null
        val named = when (motion) {
            0 -> TapeMotion.STOPPED
            1 -> TapeMotion.PLAYING
            2 -> TapeMotion.FORWARDING
            3 -> TapeMotion.REWINDING
            4 -> TapeMotion.RECORDING
            else -> error("the host answered a tape deck's motion with $motion")
        }
        return TapeDeckNow(named, counter)
    }

    /** A state save's or load's [code]; [message] as [mediaResult]'s. */
    fun stateResult(code: Int, message: () -> String): SaveStateResult = when (code) {
        STATE_DONE -> SaveStateResult.Done
        STATE_NO_FILE -> SaveStateResult.NoFile
        STATE_REFUSED -> SaveStateResult.Refused(message())
        STATE_NOT_WRITTEN -> SaveStateResult.NotWritten(message())
        else -> error("the host answered a state with $code")
    }
}
