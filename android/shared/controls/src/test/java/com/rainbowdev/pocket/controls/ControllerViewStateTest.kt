package com.rainbowdev.pocket.controls

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.KeyDef
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.OrbKeyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The CONTROLLER view as the editor drives it: tiles let go at a position,
 * or tapped. Every drop that isn't allowed leaves the profile alone and
 * puts a red line up saying why.
 */
class ControllerViewStateTest {
    private val profile = mutableStateOf(CustomInputProfile())
    private val state = ControllerViewState(
        profile,
        mutableStateOf(OrbKeyboard.FULL),
        mutableStateOf({ next: CustomInputProfile -> profile.value = next }),
        Blink()
    )

    // The left strip, laid out as the view reports it: each slot, and the
    // face (cross or well) inside the D-pad and stick slots.
    private val dpadFace = Rect(0f, 20f, 100f, 120f)
    private val stickFace = Rect(0f, 150f, 100f, 250f)
    private val dpadHeader = Offset(50f, 10f)
    private val stickHeader = Offset(50f, 140f)
    private val buttonA = Offset(250f, 20f)

    init {
        state.slotRects[ControllerSlot.DPAD] = Rect(0f, 0f, 100f, 120f)
        state.slotRects[ControllerSlot.LEFT_STICK] = Rect(0f, 130f, 100f, 250f)
        state.slotRects[ControllerSlot.A] = Rect(200f, 0f, 300f, 40f)
        state.faceRects[PadDirectional.DPAD] = dpadFace
        state.faceRects[PadDirectional.LEFT_STICK] = stickFace
    }

    private val key = PaletteTemplate.Key(KeyDef("q", "Q", action = "Q"))
    private val fires = PaletteTemplate.fire(OrbKeyboard.FULL.fireButtons).map { it as PaletteTemplate.Fire }

    private fun stickIn(mode: PadDirectionalMode) {
        profile.value = CustomInputProfile()
        state.setMode(PadDirectional.LEFT_STICK, mode)
        state.select(null)
    }

    private fun assertRefused(expected: String, what: String) {
        val before = profile.value
        assertEquals(what, expected, state.error)
        assertEquals(what, before, profile.value)
    }

    private fun dropRefused(template: PaletteTemplate, at: Offset, expected: String, what: String) {
        val before = profile.value
        state.drop(template, at)
        assertEquals(what, expected, state.error)
        assertEquals("$what: the profile is unchanged", before, profile.value)
    }

    @Test
    fun aFireButtonOnTheStickIsRefusedInEveryModeAnywhereOnIt() {
        for (mode in PadDirectionalMode.entries) {
            for (fire in fires) {
                for (at in listOf(stickHeader, stickFace.center)) {
                    stickIn(mode)
                    dropRefused(
                        fire, at, "${fire.title} GOES ON A BUTTON, NOT THE L STICK",
                        "${fire.title} at $at on a $mode stick"
                    )
                }
            }
        }
    }

    @Test
    fun aKeyOnAStickThatIsntKeysSaysToChooseKeyboard() {
        for (mode in listOf(PadDirectionalMode.JOYSTICK, PadDirectionalMode.NONE)) {
            for (at in listOf(stickHeader, stickFace.center)) {
                stickIn(mode)
                dropRefused(
                    key, at, "TAP THE L STICK'S ⚙ AND CHOOSE KEYBOARD FIRST",
                    "Q at $at on a $mode stick"
                )
            }
        }
    }

    @Test
    fun aKeyOnAKeysDpadOffItsDirectionsSaysWhereToPutIt() {
        dropRefused(key, dpadHeader, "DRAG IT ONTO ONE OF THE D-PAD'S DIRECTIONS", "Q on the D-pad's header")
        dropRefused(key, dpadFace.center, "THE D-PAD HAS NO CENTRE KEY", "Q on the D-pad's centre")
    }

    @Test
    fun aKeyOnADirectionIsSet() {
        state.drop(key, Offset(dpadFace.left + 10f, dpadFace.center.y))
        assertEquals("", state.error)
        assertEquals("Q", state.map.dpad.keys[DpadSector.WEST])
    }

    @Test
    fun aFireButtonOnAButtonIsSet() {
        state.drop(fires[2], buttonA)
        assertEquals("", state.error)
        assertEquals(PadButtonAction.Fire(2), state.map.buttons[PadButton.A])
    }

    @Test
    fun tappingATileGivesTheSameMessagesAsDroppingIt() {
        stickIn(PadDirectionalMode.KEYS)
        state.select(ControllerSlot.LEFT_STICK)
        state.tap(fires[0])
        assertRefused("B0 GOES ON A BUTTON, NOT THE L STICK", "tap B0 with the stick picked")
        state.tap(key)
        assertRefused("DRAG IT ONTO ONE OF THE L STICK'S DIRECTIONS", "tap Q with a KEYS stick picked")
    }

    @Test
    fun aRefusalIsClearedByTheNextGoodEdit() {
        state.drop(fires[0], stickHeader)
        assertTrue(state.error.isNotBlank())
        state.drop(fires[0], buttonA)
        assertEquals("", state.error)
    }

    @Test
    fun aRefusedDropPicksNothingAndKeepsWhatWasPicked() {
        state.drop(fires[0], stickHeader)
        assertNull("no settings box opens", state.selected)
        state.select(ControllerSlot.A)
        state.drop(fires[0], stickFace.center)
        assertEquals(ControllerSlot.A, state.selected)
        assertEquals("B0 GOES ON A BUTTON, NOT THE L STICK", state.error)
    }

    @Test
    fun aDropThatIsKeptPicksItsSlot() {
        state.drop(key, Offset(dpadFace.left + 10f, dpadFace.center.y))
        assertEquals(ControllerSlot.DPAD, state.selected)
        state.drop(fires[1], buttonA)
        assertEquals(ControllerSlot.A, state.selected)
    }

    @Test
    fun paletteArrowsSayWhichStripsATileIsOn() {
        // The default: A = B0 (right), B = B1 (right), SELECT = ESC (left),
        // START = RET (right), D-pad keys ← → ↑ ↓ (left).
        assertEquals("→", state.usage(fires[0]))
        assertEquals("", state.usage(fires[2]))
        fun keyTile(action: String) = PaletteTemplate.Key(KeyDef(action, action, action = action))
        assertEquals("←", state.usage(keyTile("ESC")))
        assertEquals("←", state.usage(keyTile("←")))
        assertEquals("", state.usage(key))
        state.drop(keyTile("ESC"), buttonA)
        assertEquals("↔", state.usage(keyTile("ESC")))
        assertEquals("", state.usage(fires[0]))
    }

    @Test
    fun aKeyOnASticksDirectionsCountsOnlyInKeyboardMode() {
        state.setMode(PadDirectional.DPAD, PadDirectionalMode.NONE)
        assertEquals("", state.usage(PaletteTemplate.Key(KeyDef("←", "←", action = "←"))))
    }

    @Test
    fun theControllerPaletteOffersNoJoystickOrDpad() {
        val tiles = PaletteTemplate.controllerControls(OrbKeyboard.FULL.fireButtons)
        assertFalse(PaletteTemplate.Joystick in tiles)
        assertFalse(PaletteTemplate.Dpad in tiles)
        assertEquals(listOf("B0", "B1", "B0+B1"), tiles.map { it.title })
    }

    @Test
    fun aKeyboardOfOneFireButtonOffersItAndNamesItInRefusals() {
        val oneFire = object : KeyboardLayout by OrbKeyboard.FULL {
            override val fireButtons = FireButtons.FIRE
        }
        val single = ControllerViewState(
            profile,
            mutableStateOf(oneFire),
            mutableStateOf({ next: CustomInputProfile -> profile.value = next }),
            Blink()
        )
        single.slotRects[ControllerSlot.LEFT_STICK] = Rect(0f, 130f, 100f, 250f)
        val tiles = PaletteTemplate.controllerControls(oneFire.fireButtons)
        assertEquals(listOf("FIRE"), tiles.map { it.title })
        assertEquals("FIRE", single.slotText(ControllerSlot.A))
        assertEquals("FIRE", single.slotText(ControllerSlot.B))
        single.drop(tiles.single(), stickHeader)
        assertEquals("FIRE GOES ON A BUTTON, NOT THE L STICK", single.error)
    }
}
