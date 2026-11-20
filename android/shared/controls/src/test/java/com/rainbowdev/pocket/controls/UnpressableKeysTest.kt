package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.KitKeyboard
import com.rainbowdev.pocket.core.OrbKeyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [UnpressableKeys]: the keys in a profile its keyboard can't press, wherever they sit. */
class UnpressableKeysTest {
    /** A key on the strip, a D-pad with two slices set, and the controller's X and D-pad: `~` in every place. */
    private val everywhere = CustomInputProfile(
        controls = listOf(
            CustomControl("tilde", CustomSide.LEFT, LogicalBounds(0f, 1f, 4f, 3.5f), ControlSettings.Key("~", "~")),
            CustomControl("space", CustomSide.LEFT, LogicalBounds(4f, 1f, 4f, 3.5f), ControlSettings.Key("SPC", "SPACE")),
            CustomControl(
                "pad", CustomSide.RIGHT, LogicalBounds(0f, 20f, 12f, 12f),
                ControlSettings.Dpad(DpadSector.entries.associateWith { null } + mapOf(DpadSector.NORTH to "~", DpadSector.SOUTH to "A"))
            )
        ),
        controller = ControllerMap(
            buttons = mapOf(PadButton.X to PadButtonAction.Key("~"), PadButton.A to PadButtonAction.Fire(0)),
            dpad = PadDirectionalMap(PadDirectionalMode.KEYS, mapOf(DpadSector.WEST to "~", DpadSector.EAST to "→"))
        )
    )

    @Test
    fun aKeyItsKeyboardCantPressIsFoundWhereverItIs() {
        assertEquals(
            listOf(
                UnpressableKey(KeyPlace.Strip("tilde"), "~"),
                UnpressableKey(KeyPlace.Strip("pad", DpadSector.NORTH), "~"),
                UnpressableKey(KeyPlace.Controller(ControllerSlot.X), "~"),
                UnpressableKey(KeyPlace.Controller(ControllerSlot.DPAD, DpadSector.WEST), "~")
            ),
            UnpressableKeys.of(everywhere, KitKeyboard)
        )
    }

    @Test
    fun onAKeyboardThatTypesItNothingIsFound() {
        assertEquals("the Orb types ~", emptyList<UnpressableKey>(), UnpressableKeys.of(everywhere, OrbKeyboard.SMALL))
    }

    @Test
    fun theEditorMarksEachControlAndSlotOnce() {
        val found = UnpressableKeys.of(everywhere, KitKeyboard)
        assertEquals(setOf("tilde", "pad"), found.stripControls)
        assertEquals(setOf(ControllerSlot.X, ControllerSlot.DPAD), found.controllerSlots)
    }

    @Test
    fun aProfileWithKeysItCantPressIsStillValid() {
        assertTrue(
            "a key that does nothing doesn't make the profile unusable",
            CustomInputValidator.validate(everywhere, KitKeyboard).isEmpty()
        )
    }
}
