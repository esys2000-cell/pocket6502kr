package com.rainbowdev.pocket.libretro

/** What [EngineProcesses] needs: an engine process started and connected. */
fun interface ProcessLauncher {
    /**
     * Starts an engine process and connects to it, waiting until it has;
     * null if it couldn't. [onGone] is called once, on any thread, when the
     * process dies.
     */
    fun launch(onGone: () -> Unit): EngineProcess?
}
