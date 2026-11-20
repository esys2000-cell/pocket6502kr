package com.rainbowdev.pocket.media

import com.rainbowdev.pocket.core.AppLog
import com.rainbowdev.pocket.core.MachineController
import com.rainbowdev.pocket.core.ScreenPart
import com.rainbowdev.pocket.core.TapeDeckShown
import com.rainbowdev.pocket.core.TapeKey
import com.rainbowdev.pocket.core.TapeKeyResult

/**
 * The tape deck in its light's menu: PLAY, STOP, REWIND, FORWARD and the
 * COUNTER. What it shows ([TapeDeckShown]; null when no machine with a
 * deck runs, or its deck has no tape in, and the menu offers no keys) is the
 * machine's own: the drive-light poll ([com.rainbowdev.pocket.core.MachinePolls])
 * shows it as it changes ([show]), and a key pressed shows the deck as the
 * machine has it straight after, so the menu needn't wait for the poll.
 */
class TapeDeckControls(
    private val machine: MachineController,
    private val shown: ScreenPart<TapeDeckShown?>,
    private val log: AppLog
) {
    /** The deck as the machine has it now; null when no machine with a deck runs. */
    fun show(deck: TapeDeckShown?) = shown.update { deck }

    /**
     * Presses the deck's [key]. A key the deck refuses (no tape in, the
     * machine stopped) changes nothing and is logged: the menu offers the
     * keys only while a tape is in. Inside [MachineController.exclusive].
     */
    suspend fun press(key: TapeKey) {
        val after = machine.onControl {
            val deck = capabilities.tapeDeck ?: return@onControl null
            when (val pressed = deck.press(key)) {
                TapeKeyResult.Pressed -> Unit
                is TapeKeyResult.Refused -> log.info("tape $key refused: ${pressed.reason}")
            }
            deck.now()?.let { TapeDeckShown(deck.slot, it) }
        }
        show(after)
    }
}
