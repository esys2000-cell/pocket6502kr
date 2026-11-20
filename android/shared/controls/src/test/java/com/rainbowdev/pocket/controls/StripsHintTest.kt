package com.rainbowdev.pocket.controls

import org.junit.Assert.assertEquals
import org.junit.Test

/** [StripsHint]: the TOUCH view's line for the control that's picked. */
class StripsHintTest {
    private val tilde = CustomControl("tilde", CustomSide.LEFT, LogicalBounds(0f, 1f, 4f, 3.5f), ControlSettings.Key("~", "~"))
    private val space = CustomControl("space", CustomSide.LEFT, LogicalBounds(4f, 1f, 4f, 3.5f), ControlSettings.Key("SPC", "SPACE"))
    private val pad = CustomControl("pad", CustomSide.RIGHT, LogicalBounds(0f, 20f, 12f, 12f), ControlSettings.Dpad())
    private val notValid = listOf(UnpressableKey(KeyPlace.Strip("tilde"), "~"))

    private fun hint(selected: CustomControl?, duplicate: String = "") = StripsHint.of(selected, notValid, duplicate, "Kit One")

    @Test
    fun aPickedKeyTheKeyboardCantPressSaysItDoesNothing() {
        assertEquals("NOT VALID ON THE KIT ONE: IT DOES NOTHING", hint(tilde))
    }

    @Test
    fun aPickedControlSaysWhatItsGesturesDo() {
        assertEquals("TAP $PENCIL_TOKEN TO RENAME THE KEY", hint(space))
        assertEquals("TAP A D-PAD KEY TO REMOVE IT · ⚙ CENTRE SETTINGS", hint(pad))
    }

    @Test
    fun aKeyPlacedTwiceIsSaidFirst() {
        assertEquals("the duplicate is what the player just did", "SPACE IS ALREADY ON THE STRIP", hint(tilde, "SPACE IS ALREADY ON THE STRIP"))
    }

    @Test
    fun nothingPickedSaysNothing() {
        assertEquals("", hint(null))
    }
}
