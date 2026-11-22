package com.rainbowdev.pocket.design.hints

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The ⚙ hints of the controls placed on a strip, in the editor. */
class EditorGearHintsTest {
    private val game = HintSignals(front = HintLayer.GAME, touchscreenMode = true, running = true)

    /** The hint due with [target] on screen, every hint but [id] already seen. */
    private fun next(id: HintId, target: HintTarget, signals: HintSignals): HintId? {
        val others = FakeHints.SHARED.map { it.id.key }.toSet() - id.key
        return HintRules.next(signals, setOf(target), others, FakeHints.SHARED)?.id
    }

    @Test
    fun theFireButtonsGearHintIsInTheEditor() {
        val editor = HintSignals(front = HintLayer.EDITOR)
        assertEquals(HintId.EDITOR_FIRE_GEAR, next(HintId.EDITOR_FIRE_GEAR, HintTarget.EDITOR_FIRE_GEAR, editor))
        assertNull("not over the game", next(HintId.EDITOR_FIRE_GEAR, HintTarget.EDITOR_FIRE_GEAR, game))
    }

    @Test
    fun theJoysticksGearHintIsInTheEditor() {
        val editor = HintSignals(front = HintLayer.EDITOR)
        assertEquals(HintId.EDITOR_JOYSTICK_GEAR, next(HintId.EDITOR_JOYSTICK_GEAR, HintTarget.EDITOR_JOYSTICK_GEAR, editor))
        assertNull("not over the game", next(HintId.EDITOR_JOYSTICK_GEAR, HintTarget.EDITOR_JOYSTICK_GEAR, game))
    }
}
