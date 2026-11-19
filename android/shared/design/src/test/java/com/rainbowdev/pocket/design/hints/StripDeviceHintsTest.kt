package com.rainbowdev.pocket.design.hints

import com.rainbowdev.pocket.core.PortInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The strip's touchpad and DIAL: how to use one waits until it works ([HintCatalog], [HintRules]). */
class StripDeviceHintsTest {
    private val game = HintSignals(front = HintLayer.GAME, touchscreenMode = true)

    /** The hint due with [target] on screen, every hint but [id] already seen. */
    private fun next(id: HintId, target: HintTarget, signals: HintSignals): HintId? {
        val others = FakeHints.SHARED.map { it.id.key }.toSet() - id.key
        return HintRules.next(signals, setOf(target), others, FakeHints.SHARED)?.id
    }

    @Test
    fun theTouchpadsHintWaitsForTheMouseToBeIn() {
        assertNull("it moves nothing yet", next(HintId.STRIP_TOUCHPAD, HintTarget.STRIP_TOUCHPAD, game.copy(unplugged = setOf(PortInput.Mouse))))
        assertEquals(HintId.STRIP_TOUCHPAD, next(HintId.STRIP_TOUCHPAD, HintTarget.STRIP_TOUCHPAD, game.copy(unplugged = setOf(PortInput.Dial))))
    }

    @Test
    fun theDialsHintWaitsForTheDialToBeIn() {
        assertNull("it turns nothing yet", next(HintId.STRIP_DIAL, HintTarget.STRIP_DIAL, game.copy(unplugged = setOf(PortInput.Dial))))
        assertEquals(HintId.STRIP_DIAL, next(HintId.STRIP_DIAL, HintTarget.STRIP_DIAL, game.copy(unplugged = setOf(PortInput.Mouse))))
    }

    @Test
    fun onAMachineWithoutPortsTheyAreDueAsBefore() {
        assertEquals("a built-in mouse is never unplugged", HintId.STRIP_TOUCHPAD, next(HintId.STRIP_TOUCHPAD, HintTarget.STRIP_TOUCHPAD, game))
        assertEquals(HintId.STRIP_DIAL, next(HintId.STRIP_DIAL, HintTarget.STRIP_DIAL, game))
    }
}
