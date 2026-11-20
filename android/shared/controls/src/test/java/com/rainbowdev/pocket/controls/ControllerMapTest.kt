package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.FireButtons
import com.rainbowdev.pocket.core.JoystickKind
import com.rainbowdev.pocket.core.KeyActionRegistry
import com.rainbowdev.pocket.core.KeyActions
import com.rainbowdev.pocket.core.Modifiers
import com.rainbowdev.pocket.core.KeyboardLayout
import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A profile's optional "controller" section: format and checks. */
class ControllerMapTest {
    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("custominput/$name")).readText()

    @Test
    fun sampleWithAControllerSectionLoads() {
        val profile = ProfileCodec.decode(sample("profile-v2-controller.json"))
        assertTrue(CustomInputValidator.validate(profile, OrbKeyboard.FULL).isEmpty())
        val map = requireNotNull(profile.controller)
        assertEquals(PadButtonAction.Fire(0), map.buttons[PadButton.A])
        assertEquals(PadButtonAction.Key("CTRL"), map.buttons[PadButton.L1])
        assertEquals("J", map.dpad.keys[DpadSector.WEST])
        assertEquals(PadDirectionalMode.JOYSTICK, map.leftStick.mode)
        assertEquals(0.2f, map.leftStick.shape.deadZone, 0.0001f)
        assertEquals(PadDirectionalMode.NONE, map.rightStick.mode)
    }

    @Test
    fun profilesWithoutOneHaveNone() {
        assertNull(ProfileCodec.decode(sample("profile-v1-keys.json")).controller)
    }

    @Test
    fun itSurvivesSavingAndLoading() {
        val profile = ProfileCodec.decode(sample("profile-v2-controller.json"))
        val again = ProfileCodec.decode(ProfileCodec.encode(profile).toString())
        assertEquals(profile, again)
    }

    @Test
    fun itSurvivesExportAndImport() {
        val profile = ProfileCodec.decode(sample("profile-v2-controller.json"))
        val exported = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, OrbKeyboard.FULL, profile)
        val (_, imported) = CustomInputProfileStore.parseExport(exported.toString(), OrbModel.CATALOG.keyboards)
        assertEquals(profile.controller, imported.controller)
        // No schema bump: an older app reads this export and ignores the section.
        assertEquals(1, exported.exportedProfileVersion)
    }

    @Test
    fun defaultMapIsValidForBothFamilies() {
        OrbKeyboard.entries.forEach { family ->
            val profile = CustomInputProfile(controller = ControllerMap.default(family))
            assertEquals(emptyList<String>(), CustomInputValidator.validate(profile, family))
        }
    }

    @Test
    fun startAndSelectAreTheKeyboardsPadKeys() {
        val consoleKeys = object : KeyboardLayout by OrbKeyboard.FULL {
            override val padStartKey = "SPC"
            override val padSelectKey = "TAB"
        }
        val map = ControllerMap.default(consoleKeys)
        assertEquals(PadButtonAction.Key("SPC"), map.buttons[PadButton.START])
        assertEquals(PadButtonAction.Key("TAB"), map.buttons[PadButton.SELECT])
        assertEquals(emptyList<String>(), CustomInputValidator.validate(CustomInputProfile(controller = map), consoleKeys))
    }

    /** A keyboard with no cursor keys, as the Atari's, of either joystick. */
    private fun noCursorKeys(joystick: JoystickKind) = object : KeyboardLayout by OrbKeyboard.FULL {
        override val joystick = joystick
        override fun encode(action: String, modifiers: Modifiers): Int? =
            if (action in setOf("←", "→", "↑", "↓")) null else OrbKeyboard.FULL.encode(action, modifiers)
        override val actions = KeyActions(KeyActionRegistry.SHARED.filter { it.action !in setOf("←", "→", "↑", "↓") })
    }

    @Test
    fun withNoCursorKeysTheDpadDrivesADigitalJoystickBesideTheStick() {
        val digital = noCursorKeys(JoystickKind.DIGITAL)
        val map = ControllerMap.default(digital)
        assertEquals(listOf(PadDirectional.DPAD, PadDirectional.LEFT_STICK), map.joysticks)
        assertEquals(emptyList<String>(), CustomInputValidator.validate(CustomInputProfile(controller = map), digital))
    }

    @Test
    fun withNoCursorKeysTheDpadOfAnAnalogueJoystickDoesNothing() {
        val map = ControllerMap.default(noCursorKeys(JoystickKind.ANALOGUE))
        assertEquals(PadDirectionalMap.NONE, map.dpad)
        assertEquals(listOf(PadDirectional.LEFT_STICK), map.joysticks)
    }

    @Test
    fun onlyAnAnalogueJoystickRefusesTwoInputs() {
        val both = ControllerMap(dpad = PadDirectionalMap.JOYSTICK, leftStick = PadDirectionalMap.JOYSTICK)
        val profile = CustomInputProfile(controller = both)
        assertEquals(emptyList<String>(), CustomInputValidator.validate(profile, noCursorKeys(JoystickKind.DIGITAL)))
        assertEquals(
            listOf("Only one of the D-pad and sticks can be the joystick"),
            CustomInputValidator.validate(profile, noCursorKeys(JoystickKind.ANALOGUE))
        )
    }

    @Test
    fun aKeyboardOfOneFireButtonHasItOnAAndB() {
        val oneFire = object : KeyboardLayout by OrbKeyboard.FULL {
            override val fireButtons = FireButtons.FIRE
        }
        val map = ControllerMap.default(oneFire)
        assertEquals(PadButtonAction.Fire(0), map.buttons[PadButton.A])
        assertEquals(PadButtonAction.Fire(0), map.buttons[PadButton.B])
        assertEquals(emptyList<String>(), CustomInputValidator.validate(CustomInputProfile(controller = map), oneFire))
        val second = CustomInputProfile(controller = ControllerMap(buttons = mapOf(PadButton.B to PadButtonAction.Fire(1))))
        assertEquals(listOf("Controller B must be FIRE"), CustomInputValidator.validate(second, oneFire))
    }

    @Test
    fun aKeyboardWithoutUpArrowMarksItOnAButtonButKeepsTheProfile() {
        val profile = CustomInputProfile(
            controller = ControllerMap(buttons = mapOf(PadButton.X to PadButtonAction.Key("↑")))
        )
        assertTrue("a key it lacks doesn't make the profile invalid", CustomInputValidator.validate(profile, OrbKeyboard.SMALL).isEmpty())
        assertEquals(emptyList<UnpressableKey>(), UnpressableKeys.of(profile, OrbKeyboard.FULL))
        assertEquals(
            "X holds a key the Mark I can't press",
            listOf(UnpressableKey(KeyPlace.Controller(ControllerSlot.X), "↑")),
            UnpressableKeys.of(profile, OrbKeyboard.SMALL)
        )
    }

    @Test
    fun onlyOneJoystick() {
        val profile = CustomInputProfile(
            controller = ControllerMap(
                dpad = PadDirectionalMap.JOYSTICK,
                leftStick = PadDirectionalMap.JOYSTICK
            )
        )
        assertEquals(
            listOf("Only one of the D-pad and sticks can be the joystick"),
            CustomInputValidator.validate(profile, OrbKeyboard.FULL)
        )
    }

    @Test
    fun badFireButtonAndStickSettingsAreRejected() {
        val profile = CustomInputProfile(
            controller = ControllerMap(
                buttons = mapOf(PadButton.A to PadButtonAction.Fire(3)),
                leftStick = PadDirectionalMap(mode = PadDirectionalMode.JOYSTICK, shape = JoystickShape(deadZone = 0.9f))
            )
        )
        val errors = CustomInputValidator.validate(profile, OrbKeyboard.FULL)
        assertEquals(2, errors.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownButtonNamesAreAnError() {
        withController("""{"buttons": {"z": {"key": "A"}}}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun aCentreKeyIsAnError() {
        withController("""{"dpad": {"mode": "keys", "keys": {"centre": "A"}}}""")
    }

    /** Reads a profile whose controller is [controller]. */
    private fun withController(controller: String) =
        ProfileCodec.decode(ProfileCodec.encode(CustomInputProfile()).with("controller", Json.parseToJsonElement(controller)).toString())
}
