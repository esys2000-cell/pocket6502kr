package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The tape deck's hint, on the drive lights while a tape is in a deck; and the fire button ⚙'s, in the editor. */
class TapeAndTurboHintsTest {
    private val game = HintSignals(front = HintLayer.GAME, touchscreenMode = true, running = true)

    /** The hint due with [target] on screen, every hint but [id] already seen. */
    private fun next(id: HintId, target: HintTarget, signals: HintSignals): HintId? {
        val others = FakeHints.SHARED.map { it.id.key }.toSet() - id.key
        return HintRules.next(signals, setOf(target), others, FakeHints.SHARED)?.id
    }

    @Test
    fun theTapeDecksHintWaitsForATapeInADeck() {
        assertNull("no deck with a tape: its keys aren't in the menu", next(HintId.TAPE_DECK, HintTarget.DRIVE_LIGHTS, game))
        assertEquals(HintId.TAPE_DECK, next(HintId.TAPE_DECK, HintTarget.DRIVE_LIGHTS, game.copy(tapeInDeck = true)))
    }

    @Test
    fun theFireButtonsGearHintIsInTheEditor() {
        val editor = HintSignals(front = HintLayer.EDITOR)
        assertEquals(HintId.EDITOR_FIRE_GEAR, next(HintId.EDITOR_FIRE_GEAR, HintTarget.EDITOR_FIRE_GEAR, editor))
        assertNull("not over the game", next(HintId.EDITOR_FIRE_GEAR, HintTarget.EDITOR_FIRE_GEAR, game))
    }
}
