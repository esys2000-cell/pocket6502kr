package com.pocket6502.apple.custominput

import com.pocket6502.apple.core.AppleModel
import com.pocket6502.apple.input.AppleKeyboardFamily
import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.controls.CustomInputValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The built-in profiles Pocket6502 ships for the Apple's keyboards: they load, they're valid, and no ID is ever lost. */
class ShippedProfilesTest {
    private val iie = AppleKeyboardFamily.APPLE_IIE
    private val ii = AppleKeyboardFamily.APPLE_II
    private val iigs = AppleKeyboardFamily.APPLE_IIGS

    /**
     * Every built-in ID that has ever shipped. Bookmarks and the "profile in
     * use" setting store these, so one must never be renamed or removed.
     * Add new games here; never delete a line.
     */
    private val shippedIds = setOf(
        "game-burgertime",
        "game-burgertime-ii",
        "game-karateka",
        "game-karateka-ii",
        "game-lode-runner",
        "game-lode-runner-ii",
        "game-ultima-iv",
        "game-ultima-iv-ii",
        "game-ultima-v",
        "game-ultima-v-ii",
        "game-wavy-navy",
        "game-wavy-navy-ii",
        "game-bards-tale",
        "game-beyond-castle-wolfenstein",
        "game-beyond-castle-wolfenstein-ii",
        "game-choplifter",
        "game-choplifter-ii",
        "game-drol",
        "game-drol-ii",
        "game-montezumas-revenge",
        "game-montezumas-revenge-ii",
        "game-prince-of-persia",
        "game-nox-archaist",
        "game-zaxxon",
        "game-zaxxon-ii",
        "game-controller",
        "game-controller-ii",
        "game-controller-gs",
        "game-mouse-gs",
        "game-joystick",
        "game-joystick-ii",
        "game-joystick-gs",
        "game-paddles",
        "game-paddles-ii",
        "game-paddles-gs"
    )

    /** The Gamepad built-ins carry exactly the app's default controller map. */
    @Test
    fun theGamepadBuiltInsHoldTheDefaultMap() {
        listOf("controller.json" to iie, "controller-ii.json" to ii, "controller-gs.json" to iigs).forEach { (name, family) ->
            val file = bundledFiles().first { it.name == name }
            val (fileFamily, profile) = BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards)
            assertEquals(name, family, fileFamily)
            assertEquals(name, "Gamepad", profile.name)
            assertEquals(name, ControllerMap.default(family), profile.controller)
            assertTrue("$name has no touch controls", profile.controls.isEmpty())
            assertEquals(name, family.gamepadProfileId, profile.id)
        }
    }

    /** Each Apple keyboard has a Joystick built-in: the stick and both of the Apple's buttons. */
    @Test
    fun eachKeyboardHasAJoystickBuiltInWithBothButtons() {
        listOf("joystick.json" to iie, "joystick-ii.json" to ii, "joystick-gs.json" to iigs).forEach { (name, family) ->
            val file = bundledFiles().first { it.name == name }
            val (fileFamily, profile) = BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards)
            assertEquals(name, family, fileFamily)
            assertEquals(name, "Joystick", profile.name)
            assertEquals(
                name,
                listOf(ControlSettings.Joystick(), ControlSettings.PaddleButton(1), ControlSettings.PaddleButton(0)),
                profile.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
            )
        }
    }

    /** Each Apple keyboard has a Paddles built-in: the DIAL (paddle 0) and its PADDLE FIRE. */
    @Test
    fun eachKeyboardHasAPaddlesBuiltIn() {
        listOf("paddles.json" to iie, "paddles-ii.json" to ii, "paddles-gs.json" to iigs).forEach { (name, family) ->
            val file = bundledFiles().first { it.name == name }
            val (fileFamily, profile) = BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards)
            assertEquals(name, family, fileFamily)
            assertEquals(name, "Paddles", profile.name)
            assertEquals(
                name,
                listOf(ControlSettings.Dial, ControlSettings.DialFire),
                profile.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
            )
        }
    }

    /** Every profile file Pocket6502 has ever written or shipped carries this id: a new one would refuse them all. */
    @Test
    fun theProfileFormatIdNeverChanges() {
        assertEquals("pocket6502-custom-profile", AppleModel.CATALOG.keyboards.profileFormat)
    }

    @Test
    fun everyShippedBuiltInIdStillExists() {
        val ids = bundledFiles().map { BuiltInProfiles.parse(it.readText(), AppleModel.CATALOG.keyboards).second.id }.toSet()

        val missing = shippedIds - ids
        assertTrue(
            "Built-in IDs removed or renamed: $missing. Players' bookmarks use them; restore them.",
            missing.isEmpty()
        )
        val unlisted = ids - shippedIds
        assertTrue("New built-in IDs $unlisted: add them to shippedIds.", unlisted.isEmpty())
    }

    /** Every file that ships must load, be valid for its family, and have a unique ID and name. */
    @Test
    fun bundledGameProfilesAreValid() {
        val files = bundledFiles()
        val parsed = files.sortedBy { it.name }.map { file ->
            val (family, profile) = runCatching { BuiltInProfiles.parse(file.readText(), AppleModel.CATALOG.keyboards) }
                .getOrElse { throw AssertionError("${file.name}: ${it.message}", it) }
            // Checked against the file's own machine: an Apple II file can't
            // use keys the Apple II doesn't have (↑ ↓, TAB, DEL, CAPS...).
            val errors = CustomInputValidator.validate(profile, family)
            assertTrue("${file.name}: $errors", errors.isEmpty())
            family to profile
        }
        val ids = parsed.map { it.second.id }
        assertEquals("Duplicate built-in IDs: $ids", ids.size, ids.toSet().size)
        // The same game can ship for both machines, but only once per machine.
        parsed.groupBy({ it.first }, { it.second.name.lowercase() }).forEach { (family, names) ->
            assertEquals("Duplicate built-in names for $family: $names", names.size, names.toSet().size)
        }
    }

    private fun bundledFiles(): List<File> {
        val directory = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        val files = directory.listFiles { file -> file.extension == "json" }.orEmpty().toList()
        assertTrue("No built-in profiles found in ${directory.absolutePath}", files.isNotEmpty())
        return files
    }
}
