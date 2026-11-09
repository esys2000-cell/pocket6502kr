package com.rainbowdev.pocket.controls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Makes one thing in the editor blink a few times, so it's easy to find: the
 * other copy of a duplicated key, or the slot a real controller press picked.
 */
@Stable
internal class Blink<T> {
    private var target by mutableStateOf<T?>(null)
    private var on by mutableStateOf(false)

    /** Goes up with each [start], so a new blink restarts the old one. */
    var count by mutableIntStateOf(0)
        private set

    /** What's lit right now (null between flashes and once it's done). */
    val lit: T? get() = if (on) target else null

    fun start(what: T) {
        target = what
        count++
    }

    internal suspend fun run() {
        repeat(FLASHES * 2) {
            on = !on
            delay(FLASH_MS)
        }
        on = false
        target = null
    }

    companion object {
        const val FLASHES = 3
        const val FLASH_MS = 170L
    }
}

@Composable
internal fun <T> rememberBlink(): Blink<T> {
    val blink = remember { Blink<T>() }
    LaunchedEffect(blink.count) {
        if (blink.count != 0) blink.run()
    }
    return blink
}
