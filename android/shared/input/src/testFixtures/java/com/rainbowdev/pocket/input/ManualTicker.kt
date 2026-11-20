package com.rainbowdev.pocket.input

/** A [Ticker] whose time moves only when a test says ([advance]), on the test's thread. */
class ManualTicker : Ticker {
    private class Repeat(val periodMs: Long, var nextMs: Long, val tick: () -> Unit) {
        var stopped = false
    }

    private val repeats = mutableListOf<Repeat>()
    private var nowMs = 0L

    /** The repeating calls not stopped. */
    val running: Int get() = repeats.count { !it.stopped }

    override fun every(periodMs: Long, tick: () -> Unit): Ticking {
        val repeat = Repeat(periodMs, nowMs + periodMs, tick).also { repeats += it }
        return Ticking { repeat.stopped = true }
    }

    /** [ms] go by: each call due in them runs, in time order. */
    fun advance(ms: Long) {
        val until = nowMs + ms
        while (true) {
            val due = repeats.filter { !it.stopped && it.nextMs <= until }.minByOrNull { it.nextMs } ?: break
            nowMs = due.nextMs
            due.nextMs += due.periodMs
            due.tick()
        }
        nowMs = until
        repeats.removeAll { it.stopped }
    }
}
