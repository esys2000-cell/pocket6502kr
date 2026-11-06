package com.pocket6502.custominput

import com.pocket6502.input.AppleKeyboardFamily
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
        val profile = CustomInputProfileStore.parse(sample(name))
        val errors = CustomInputValidator.validate(profile, family)
        assertTrue("$name: $errors", errors.isEmpty())
        return profile
    }

    @Test
    fun v1KeysLoad() {
        val profile = loadProfile("profile-v1-keys.json")

        assertEquals(CUSTOM_SCHEMA_VERSION, profile.schemaVersion)
        assertEquals(listOf("SPC", "RET", "\u0013"), profile.controls.map { it.action })
        assertEquals(listOf("FIRE", "", "SOUND\nOFF"), profile.controls.map { it.text })
        assertEquals(LogicalBounds(1f, 1f, 4f, 3.5f), profile.controls.first().bounds)
    }

    @Test
    fun v1DpadJoystickAndButtonsLoad() {
        val profile = loadProfile("profile-v1-dpad.json")
        val byId = profile.controls.associateBy { it.id }

        val dpad = byId.getValue("left-dpad")
        assertEquals("S", dpad.dpadAssignments[DpadSector.CENTRE])
        assertEquals("Q", dpad.dpadAssignments[DpadSector.NORTH_WEST])
        assertEquals("C", dpad.dpadAssignments[DpadSector.SOUTH_EAST])

        val stick = byId.getValue("right-stick")
        assertEquals(0.2f, stick.deadZone, 0.0001f)
        assertEquals(1.5f, stick.sensitivity, 0.0001f)
        assertEquals(0.8f, stick.responseCurve, 0.0001f)

        assertEquals(0, byId.getValue("right-b0").buttonIndex)
        assertEquals(2, byId.getValue("right-b01").buttonIndex)
    }

    @Test
    fun v1DuplicatesLoad() {
        val profile = loadProfile("profile-v1-duplicates.json")
        val fireKeys = profile.controls.filter { it.action == "L" }

        assertEquals(listOf("FIRE", "SHOOT"), fireKeys.map { it.text })
        assertEquals("L", profile.controls.first().dpadAssignments[DpadSector.CENTRE])
    }

    @Test
    fun v1ExportImports() {
        val (family, profile) = CustomInputProfileStore.parseExport(sample("export-v1.json"))

        assertEquals(AppleKeyboardFamily.APPLE_IIE, family)
        assertEquals("Sample v1 export", profile.name)
        assertEquals("L", profile.controls.single().action)
        assertEquals("FIRE", profile.controls.single().text)
    }

    @Test
    fun v1DpadDefaultsToPressingTheCentreOnLiftAndSlide() {
        val dpad = loadProfile("profile-v1-dpad.json").controls.first { it.id == "left-dpad" }

        assertTrue(dpad.centreOnLift)
        assertTrue(dpad.centreOnSlide)
        assertEquals(false, dpad.hasCustomCentre)
    }

    @Test
    fun v2DpadCentreSettingsLoadPerPad() {
        val byId = loadProfile("profile-v2-dpad-centre.json").controls.associateBy { it.id }

        val move = byId.getValue("left-move")
        assertTrue(move.centreOnLift)
        assertTrue(move.centreOnSlide)

        val aim = byId.getValue("right-aim")
        assertEquals(false, aim.centreOnLift)
        assertEquals(false, aim.centreOnSlide)
        assertEquals("L", aim.dpadAssignments[DpadSector.CENTRE])
    }

    @Test
    fun v3MouseControlsLoad() {
        val byId = loadProfile("profile-v3-mouse.json", AppleKeyboardFamily.APPLE_IIGS)
            .controls.associateBy { it.id }

        assertEquals(CustomControlType.TOUCHPAD, byId.getValue("left-pad").type)
        assertEquals(LogicalBounds(0f, 4f, 12f, 28f), byId.getValue("left-pad").bounds)
        assertEquals(CustomControlType.MOUSE_BUTTON, byId.getValue("right-click").type)
        assertEquals("ESC", byId.getValue("left-esc").action)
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
                val reloaded = CustomInputProfileStore.parse(
                    CustomInputProfileStore.encode(profile).toString()
                )
                assertEquals(name, profile, reloaded)
            }
    }
}
