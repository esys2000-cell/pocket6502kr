package com.pocket6502.apple.custominput

import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.rainbowdev.pocket.controls.CUSTOM_SCHEMA_VERSION
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.CustomInputProfile
import com.rainbowdev.pocket.controls.CustomInputProfileStore
import com.rainbowdev.pocket.controls.CustomInputValidator
import com.rainbowdev.pocket.controls.DpadSector
import com.rainbowdev.pocket.controls.JoystickShape
import com.rainbowdev.pocket.controls.LogicalBounds
import com.rainbowdev.pocket.controls.ProfileCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real profile files in every format version the app has ever saved. If one
 * of these stops loading, people's saved and shared layouts would break.
 * When a new version is added, add samples for it; never delete old ones.
 */
class CustomProfileSamplesTest {
    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("custominput/$name")) {
            "Missing test sample $name"
        }.readText()

    private fun loadProfile(
        name: String,
        family: AppleKeyboardFamily = AppleKeyboardFamily.APPLE_IIE
    ): CustomInputProfile {
        val profile = ProfileCodec.decode(sample(name))
        val errors = CustomInputValidator.validate(profile, family)
        assertTrue("$name: $errors", errors.isEmpty())
        return profile
    }

    @Test
    fun v1KeysLoad() {
        val profile = loadProfile("profile-v1-keys.json")

        assertEquals(CUSTOM_SCHEMA_VERSION, profile.schemaVersion)
        assertEquals(
            listOf(
                ControlSettings.Key("SPC", "FIRE"),
                ControlSettings.Key("RET", ""),
                ControlSettings.Key("\u0013", "SOUND\nOFF")
            ),
            profile.controls.map { it.settings }
        )
        assertEquals(LogicalBounds(1f, 1f, 4f, 3.5f), profile.controls.first().bounds)
    }

    @Test
    fun v1DpadJoystickAndButtonsLoad() {
        val profile = loadProfile("profile-v1-dpad.json")
        val byId = profile.controls.associateBy { it.id }

        val dpad = byId.getValue("left-dpad").settings as ControlSettings.Dpad
        assertEquals("S", dpad.assignments[DpadSector.CENTRE])
        assertEquals("Q", dpad.assignments[DpadSector.NORTH_WEST])
        assertEquals("C", dpad.assignments[DpadSector.SOUTH_EAST])

        assertEquals(
            ControlSettings.Joystick(JoystickShape(deadZone = 0.2f, sensitivity = 1.5f, responseCurve = 0.8f)),
            byId.getValue("right-stick").settings
        )
        assertEquals(ControlSettings.PaddleButton(0), byId.getValue("right-b0").settings)
        assertEquals(ControlSettings.PaddleButton(2), byId.getValue("right-b01").settings)
    }

    @Test
    fun v1DuplicatesLoad() {
        val profile = loadProfile("profile-v1-duplicates.json")
        val keys = profile.controls.map { it.settings }.filterIsInstance<ControlSettings.Key>()

        assertEquals(listOf(ControlSettings.Key("L", "FIRE"), ControlSettings.Key("L", "SHOOT")), keys)
        assertEquals("L", (profile.controls.first().settings as ControlSettings.Dpad).assignments[DpadSector.CENTRE])
    }

    @Test
    fun v1ExportImports() {
        val (family, profile) = CustomInputProfileStore.parseExport(sample("export-v1.json"), AppleModel.CATALOG.keyboards)

        assertEquals(AppleKeyboardFamily.APPLE_IIE, family)
        assertEquals("Sample v1 export", profile.name)
        assertEquals(ControlSettings.Key("L", "FIRE"), profile.controls.single().settings)
    }

    @Test
    fun v1DpadDefaultsToPressingTheCentreOnLiftAndSlide() {
        val dpad = loadProfile("profile-v1-dpad.json").controls.first { it.id == "left-dpad" }.settings
            as ControlSettings.Dpad

        assertTrue(dpad.centreOnLift)
        assertTrue(dpad.centreOnSlide)
        assertEquals(false, dpad.hasCustomCentre)
    }

    @Test
    fun v2DpadCentreSettingsLoadPerPad() {
        val byId = loadProfile("profile-v2-dpad-centre.json").controls.associate {
            it.id to it.settings as ControlSettings.Dpad
        }

        val move = byId.getValue("left-move")
        assertTrue(move.centreOnLift)
        assertTrue(move.centreOnSlide)

        val aim = byId.getValue("right-aim")
        assertEquals(false, aim.centreOnLift)
        assertEquals(false, aim.centreOnSlide)
        assertEquals("L", aim.assignments[DpadSector.CENTRE])
    }

    @Test
    fun v3MouseControlsLoad() {
        val byId = loadProfile("profile-v3-mouse.json", AppleKeyboardFamily.APPLE_IIGS)
            .controls.associateBy { it.id }

        assertEquals(ControlSettings.Touchpad(), byId.getValue("left-pad").settings)
        assertEquals(LogicalBounds(0f, 4f, 12f, 28f), byId.getValue("left-pad").bounds)
        assertEquals(ControlSettings.MouseButton(), byId.getValue("right-click").settings)
        assertEquals("ESC", (byId.getValue("left-esc").settings as ControlSettings.Key).action)
    }

    @Test
    fun samplesSurviveASaveAndReload() {
        listOf(
            "profile-v1-keys.json" to AppleKeyboardFamily.APPLE_IIE,
            "profile-v1-dpad.json" to AppleKeyboardFamily.APPLE_IIE,
            "profile-v1-duplicates.json" to AppleKeyboardFamily.APPLE_IIE,
            "profile-v2-dpad-centre.json" to AppleKeyboardFamily.APPLE_IIE,
            "profile-v3-mouse.json" to AppleKeyboardFamily.APPLE_IIGS
        )
            .forEach { (name, family) ->
                val profile = loadProfile(name, family)
                val reloaded = ProfileCodec.decode(
                    ProfileCodec.encode(profile).toString()
                )
                assertEquals(name, profile, reloaded)
            }
    }
}
