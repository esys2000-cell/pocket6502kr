package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TOUCHSCREEN and CONTROLLER play INPUT → PROFILES' profile: a hint says so, once ([HintCatalog]). */
class ProfileChoiceHintTest {
    private val strips = setOf(HintTarget.LEFT_STRIP, HintTarget.RIGHT_STRIP)
    private val game = HintSignals(front = HintLayer.GAME)

    /** The hint due over the strips once every hint but [id] has been seen. */
    private fun next(signals: HintSignals, id: HintId = HintId.PROFILE_CHOICE): HintId? {
        val others = FakeHints.SHARED.map { it.seenKey }.toSet() - id.key
        return HintRules.next(signals, strips, others, FakeHints.SHARED)?.id
    }

    @Test
    fun touchscreenPointsAtProfiles() {
        assertEquals("the strips play the chosen profile", HintId.PROFILE_CHOICE, next(game.copy(touchscreenMode = true)))
    }

    @Test
    fun controllerPointsAtProfiles() {
        assertEquals("the controller plays the chosen profile", HintId.PROFILE_CHOICE,
            next(game.copy(controllerMode = true, controllerConnected = true)))
    }

    @Test
    fun theKeyboardsHaveNoProfileToPoint() {
        assertNull("SPLIT plays no profile", next(game.copy(splitMode = true)))
    }

    @Test
    fun inControllerItWaitsForTheBlankStripsToBeExplained() {
        val seen = FakeHints.SHARED.map { it.seenKey }.toSet() - HintId.PROFILE_CHOICE.key - HintId.CONTROLLER_MODE.key
        val inController = game.copy(controllerMode = true, controllerConnected = true)
        assertEquals("why the strips are empty comes first", HintId.CONTROLLER_MODE,
            HintRules.next(inController, strips, seen, FakeHints.SHARED)?.id)
    }
}
