package com.rainbowdev.pocket.controls

import com.pocket6502.input.AppleKeyboardFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The CONTROLLER view's rules (CONTROLLER_INPUT_DESIGN.md, Part 6). */
class ControllerMapEditTest {
    private val default = ControllerMap.default(AppleKeyboardFamily.APPLE_IIE)

    @Test
    fun theDpadCrossReadsItsThreeByThreeGrid() {
        // 90 × 90: cells are 30 wide.
        assertEquals(DpadSector.NORTH, crossSector(androidx.compose.ui.geometry.Offset(45f, 10f), 90, 90))
        assertEquals(DpadSector.NORTH_EAST, crossSector(androidx.compose.ui.geometry.Offset(80f, 10f), 90, 90))
        assertEquals(DpadSector.CENTRE, crossSector(androidx.compose.ui.geometry.Offset(45f, 45f), 90, 90))
        assertEquals(DpadSector.WEST, crossSector(androidx.compose.ui.geometry.Offset(5f, 45f), 90, 90))
        assertEquals(DpadSector.SOUTH_WEST, crossSector(androidx.compose.ui.geometry.Offset(5f, 89f), 90, 90))
        // A point on the far edge stays in the last cell.
        assertEquals(DpadSector.SOUTH_EAST, crossSector(androidx.compose.ui.geometry.Offset(90f, 90f), 90, 90))
    }

    @Test
    fun aProfileWithoutButtonsShowsTheDefault() {
        assertEquals(default, ControllerMapEdit.shown(CustomInputProfile(), AppleKeyboardFamily.APPLE_IIE))
    }

    @Test
    fun droppingAKeyOnAButtonSetsIt() {
        val edit = ControllerMapEdit.drop(default, ControllerSlot.X, SlotValue.Action(PadButtonAction.Key("SPC")))
        assertEquals(PadButtonAction.Key("SPC"), edit.map!!.buttons[PadButton.X])
        assertEquals("", edit.message)
    }

    @Test
    fun droppingReplacesWhatWasThere() {
        val edit = ControllerMapEdit.drop(default, ControllerSlot.A, SlotValue.Action(PadButtonAction.Fire(1)))
        assertEquals(PadButtonAction.Fire(1), edit.map!!.buttons[PadButton.A])
    }

    @Test
    fun nothingClearsAButton() {
        val edit = ControllerMapEdit.drop(default, ControllerSlot.START, SlotValue.Clear)
        assertNull(edit.map!!.buttons[PadButton.START])
        assertEquals("–", ControllerMapEdit.slotText(edit.map!!, ControllerSlot.START))
    }

    @Test
    fun aKeyCantBeDroppedOnTheWholeDpad() {
        val noKeys = ControllerMapEdit.setMode(default, PadDirectional.DPAD, PadDirectionalMode.NONE).map!!
        val edit = ControllerMapEdit.drop(noKeys, ControllerSlot.DPAD, SlotValue.Action(PadButtonAction.Key("A")))
        assertNull(edit.map)
        assertTrue(edit.isError)
        assertEquals("TAP THE D-PAD'S ⚙ AND CHOOSE KEYBOARD FIRST", edit.message)
        val onKeys = ControllerMapEdit.drop(default, ControllerSlot.DPAD, SlotValue.Action(PadButtonAction.Key("A")))
        assertTrue(onKeys.isError)
        assertEquals("DRAG IT ONTO ONE OF THE D-PAD'S DIRECTIONS", onKeys.message)
    }

    @Test
    fun aFireButtonNeverGoesOnTheDpadOrAStickWhateverItsMode() {
        for (mode in PadDirectionalMode.entries) {
            val map = ControllerMapEdit.setMode(default, PadDirectional.LEFT_STICK, mode).map!!
            for ((index, label) in listOf(0 to "B0", 1 to "B1", 2 to "B0+B1")) {
                val edit = ControllerMapEdit.drop(
                    map, ControllerSlot.LEFT_STICK, SlotValue.Action(PadButtonAction.Fire(index))
                )
                assertNull("$label on a $mode stick", edit.map)
                assertTrue(edit.isError)
                assertEquals("$label GOES ON A BUTTON, NOT THE L STICK", edit.message)
            }
        }
    }

    @Test
    fun theJoystickMovesAndSaysFromWhere() {
        val edit = ControllerMapEdit.setMode(default, PadDirectional.RIGHT_STICK, PadDirectionalMode.JOYSTICK)
        val map = edit.map!!
        assertEquals(PadDirectionalMode.JOYSTICK, map.rightStick.mode)
        assertEquals(PadDirectionalMode.NONE, map.leftStick.mode)
        assertEquals("JOYSTICK MOVED FROM L STICK", edit.message)
        assertTrue(CustomInputValidator.validate(CustomInputProfile(controller = map), AppleKeyboardFamily.APPLE_IIE).isEmpty())
    }

    @Test
    fun directionKeysNeedKeysMode() {
        val refused = ControllerMapEdit.dropOnDirection(default, PadDirectional.RIGHT_STICK, DpadSector.NORTH, "I")
        assertNull(refused.map)
        val keys = ControllerMapEdit.setMode(default, PadDirectional.RIGHT_STICK, PadDirectionalMode.KEYS).map!!
        val edit = ControllerMapEdit.dropOnDirection(keys, PadDirectional.RIGHT_STICK, DpadSector.NORTH, "I")
        assertEquals("I", edit.map!!.rightStick.keys[DpadSector.NORTH])
    }

    @Test
    fun keysAreKeptWhenSwitchingModeAndBack() {
        val noKeys = ControllerMapEdit.setMode(default, PadDirectional.DPAD, PadDirectionalMode.NONE).map!!
        val back = ControllerMapEdit.setMode(noKeys, PadDirectional.DPAD, PadDirectionalMode.KEYS).map!!
        assertEquals(default.dpad.keys, back.dpad.keys)
    }

    @Test
    fun theSameKeyTwiceIsAllowedWithANote() {
        val edit = ControllerMapEdit.drop(default, ControllerSlot.Y, SlotValue.Action(PadButtonAction.Key("RET")))
        assertEquals(PadButtonAction.Key("RET"), edit.map!!.buttons[PadButton.Y])
        assertEquals("RET IS ALSO ON START", edit.message)
        val onDpad = ControllerMapEdit.drop(default, ControllerSlot.X, SlotValue.Action(PadButtonAction.Key("←")))
        assertEquals("← IS ALSO ON D-PAD", onDpad.message)
    }

    @Test
    fun clearingADirection() {
        val map = ControllerMapEdit.clearDirection(default, PadDirectional.DPAD, DpadSector.NORTH)
        assertNull(map.dpad.keys[DpadSector.NORTH])
        assertEquals("←", map.dpad.keys[DpadSector.WEST])
    }

    @Test
    fun slotTexts() {
        assertEquals("B0", ControllerMapEdit.slotText(default, ControllerSlot.A))
        assertEquals("ESC", ControllerMapEdit.slotText(default, ControllerSlot.SELECT))
        assertEquals("JOYSTICK", ControllerMapEdit.slotText(default, ControllerSlot.LEFT_STICK))
        assertEquals("KEYBOARD", ControllerMapEdit.slotText(default, ControllerSlot.DPAD))
        assertEquals("–", ControllerMapEdit.slotText(default, ControllerSlot.RIGHT_STICK))
    }

    @Test
    fun everyInputHasOneSlot() {
        assertEquals(PadButton.entries.toSet(), ControllerSlot.entries.mapNotNull { it.button }.toSet())
        assertEquals(PadButton.entries.size, ControllerSlot.entries.count { it.button != null })
        assertEquals(PadDirectional.entries.toSet(), ControllerSlot.entries.mapNotNull { it.directional }.toSet())
        assertTrue(ControllerSlot.entries.all { (it.button == null) != (it.directional == null) })
    }
}
