package com.rainbowdev.pocket.libretro

/** The codes [ILibretroEngine] returns: lr_host.h's lr_result, and engine_jni.c's own. */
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
}
