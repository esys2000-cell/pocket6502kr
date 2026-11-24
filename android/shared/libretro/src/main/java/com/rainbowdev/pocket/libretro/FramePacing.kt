package com.rainbowdev.pocket.libretro

/**
 * Who keeps a game's frame time in the engine process (runner.h's
 * `runner_pacing`, whose values are [hostCode]).
 */
enum class FramePacing(internal val hostCode: Int) {
    /**
     * The host: each frame waits its turn at the core's rate times SYS →
     * SPEED. Most cores run a frame as fast as they can and leave the time
     * to the frontend.
     */
    HOST(0),

    /**
     * The core: it waits inside each frame until its frame is due, so the
     * host runs frames back to back and the core's waits set the pace (two
     * clocks would fight). Its machine offers normal speed only. With SYS →
     * FAST LOADING on, a load still runs flat out: the core is told the
     * frontend is fast-forwarding, and stops waiting.
     */
    CORE(1)
}
