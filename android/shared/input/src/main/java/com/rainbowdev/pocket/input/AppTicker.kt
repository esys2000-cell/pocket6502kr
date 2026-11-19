package com.rainbowdev.pocket.input

import android.os.Handler
import android.os.Looper

/** [Ticker] on the main thread, where the touch controls and [KeyInputHandler] run. */
class AppTicker : Ticker {
    private val handler = Handler(Looper.getMainLooper())

    override fun every(periodMs: Long, tick: () -> Unit): Ticking {
        val repeat = object : Runnable {
            override fun run() {
                tick()
                handler.postDelayed(this, periodMs)
            }
        }
        handler.postDelayed(repeat, periodMs)
        return Ticking { handler.removeCallbacks(repeat) }
    }
}
