package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.controls.CustomInputValidator
import com.rainbowdev.pocket.controls.KeyLabelRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The built-in profiles the family ships for the C64's keyboard: they load, they're valid, and no ID is ever lost. */
class C64ShippedProfilesTest {
    /**
     * Every built-in ID that has ever shipped. Bookmarks and the "profile in
     * use" setting store these, so one must never be renamed or removed.
     */
    private val shippedIds = setOf(
        "game-controller-c64", "game-joystick-c64", "game-mouse-c64", "game-paddles-c64",
        "game-elite-c64", "game-last-ninja-c64"
    )

    private val files = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        .listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }

    private val bundled = files.associate { it.name to BuiltInProfiles.parse(it.readText(), C64Model.CATALOG.keyboards) }

    @Test
    fun theGamepadBuiltInHoldsTheDefaultMap() {
        val (family, profile) = bundled.getValue("controller-c64.json")
        assertEquals(C64Keyboard, family)
        assertEquals("Gamepad", profile.name)
        assertEquals(C64Keyboard.gamepadProfileId, profile.id)
        assertEquals(ControllerMap.default(C64Keyboard), profile.controller)
        assertTrue("no touch controls", profile.controls.isEmpty())
    }

    @Test
    fun theMouseAndPaddlesBuiltInsHoldTheirDevicesControls() {
        assertEquals(
            listOf(ControlSettings.Touchpad(), ControlSettings.MouseButton(0), ControlSettings.MouseButton(1)),
            bundled.getValue("mouse-c64.json").second.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
        )
        assertEquals(
            listOf(ControlSettings.Dial, ControlSettings.DialFire),
            bundled.getValue("paddles-c64.json").second.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
        )
    }

    @Test
    fun everyShippedBuiltInIdStillExistsAndNoneIsUnlisted() {
        assertEquals(shippedIds, bundled.values.map { it.second.id }.toSet())
    }

    @Test
    fun everyKeyOnABuiltInIsOneTheC64Presses() {
        bundled.forEach { (name, parsed) ->
            parsed.second.controls.map { it.settings }.filterIsInstance<ControlSettings.Key>().forEach { key ->
                assertNotNull("$name's ${key.text} sends ${key.action}, which the C64 has no key for", C64Keyboard.strokeFor(key.action))
            }
        }
    }

    /** Each key's label as its file writes it: the reader shortens a long one, so only the file shows it. */
    @Test
    fun everyLabelOnABuiltInFitsAKeyUncut() {
        files.forEach { file ->
            val controls = Json.parseToJsonElement(file.readText()).jsonObject.getValue("profile").jsonObject.getValue("controls")
            controls.jsonArray.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }.forEach { label ->
                assertEquals("${file.name}'s ${label.replace('\n', ' ')} is cut down to fit a key", label, KeyLabelRules.normalize(label))
            }
        }
    }

    @Test
    fun bundledProfilesAreValid() {
        bundled.forEach { (name, parsed) ->
            val (family, profile) = parsed
            assertEquals(name, emptyList<String>(), CustomInputValidator.validate(profile, family))
        }
    }
}
