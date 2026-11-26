package com.rainbowdev.pocket.commodore

import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.controls.CustomInputValidator
import org.junit.Assert.assertEquals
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
        "game-elite-c64", "game-last-ninja-c64", "game-ultima-iv-c64", "game-ultima-v-c64"
    )

    private val bundled = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        .listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
        .associate { it.name to BuiltInProfiles.parse(it.readText(), C64Model.CATALOG.keyboards) }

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
    fun bundledProfilesAreValid() {
        bundled.forEach { (name, parsed) ->
            val (family, profile) = parsed
            assertEquals(name, emptyList<String>(), CustomInputValidator.validate(profile, family))
        }
    }
}
