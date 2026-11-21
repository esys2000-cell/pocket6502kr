package com.rainbowdev.pocket.libretro

import com.rainbowdev.pocket.core.ProgramStartOutcome
import com.rainbowdev.pocket.core.TextGrid

/**
 * A start's [TypedStart], step by step as START A PROGRAM's progress is
 * polled ([outcome]): waiting for its text on the screen, then typing its
 * keys, then over. It gives up when the text hasn't shown in time, or the
 * keys can't be typed.
 */
class StartTyping(
    private val typed: TypedStart,
    private val keyboard: Keyboard,
    private val clock: RunningClock
) {
    /** What the typing needs of the running machine. */
    interface Keyboard {
        /** The machine's text screen now; null when it can't be read. */
        fun screen(): TextGrid?
        /** As [com.rainbowdev.pocket.core.PastePort.start]: the count taken, or < 0. */
        fun type(keys: ByteArray): Int
        /** As [com.rainbowdev.pocket.core.PastePort.remaining]: -1 once typed. */
        fun remaining(): Int
    }

    private var stage = Stage.WAITING

    private enum class Stage { WAITING, TYPING, OVER }

    /** How the start is going now; moves it on. */
    @Synchronized
    fun outcome(): ProgramStartOutcome = when (stage) {
        Stage.WAITING -> when {
            keyboard.screen()?.shows(typed.waitFor) == true -> type()
            clock.elapsedMs() > typed.giveUpAfterMs -> over("\"${typed.waitFor}\" never showed")
            else -> ProgramStartOutcome.Waiting
        }
        Stage.TYPING -> if (keyboard.remaining() < 0) over(TYPED) else ProgramStartOutcome.Waiting
        Stage.OVER -> ProgramStartOutcome.Ended(ALREADY_OVER)
    }

    private fun type(): ProgramStartOutcome {
        if (keyboard.type(typed.keys) < typed.keys.size) return over("the keys couldn't be typed")
        stage = Stage.TYPING
        return ProgramStartOutcome.Waiting
    }

    private fun over(how: String): ProgramStartOutcome {
        stage = Stage.OVER
        return ProgramStartOutcome.Ended(how)
    }

    /** [text] on any row, in any case: Atari BASIC says READY, Altirra BASIC Ready. */
    private fun TextGrid.shows(text: String): Boolean = (0 until screenRows).any { line(it).contains(text, ignoreCase = true) }

    companion object {
        const val TYPED = "typed"
        const val ALREADY_OVER = "over"
    }
}
