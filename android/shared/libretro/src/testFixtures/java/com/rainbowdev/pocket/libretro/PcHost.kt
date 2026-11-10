package com.rainbowdev.pocket.libretro

import java.io.File

/** What the PC tests read from the host that the app has no call for (src/test/pc/pc_host_jni.c). */
object PcHost {
    init {
        System.loadLibrary("pocketpctest")
    }

    /**
     * [name] in the folder of libraries pcTest's JVM loads from (the fake
     * core's among them): a core is opened by its path on the PC, as
     * dlopen doesn't look where the JVM does.
     */
    fun library(name: String): File = File(System.getProperty("java.library.path"), name)

    /** The machine's RAM, read between frames; null if the core shows none. */
    fun systemRam(): ByteArray? = nativeSystemRam()

    @JvmStatic private external fun nativeSystemRam(): ByteArray?
}
