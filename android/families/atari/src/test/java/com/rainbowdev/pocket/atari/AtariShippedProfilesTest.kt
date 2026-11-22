package com.rainbowdev.pocket.atari

import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.controls.CustomInputValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The built-in profiles the family ships for the Atari's keyboard: they load, they're valid, and no ID is ever lost. */
class AtariShippedProfilesTest {
    /**
     * Every built-in ID that has ever shipped. Bookmarks and the "profile in
     * use" setting store these, so one must never be renamed or removed.
     */
    private val shippedIds = setOf("game-controller-atari", "game-joystick-atari", "game-paddles-atari")

    private val bundled = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        .listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
        .associate { it.name to BuiltInProfiles.parse(it.readText(), AtariModel.CATALOG.keyboards) }

    @Test
    fun theGamepadBuiltInHoldsTheDefaultMap() {
        val (family, profile) = bundled.getValue("controller-atari.json")
        assertEquals(AtariKeyboard, family)
        assertEquals(AtariKeyboard.gamepadProfileId, profile.id)
        assertEquals(ControllerMap.default(AtariKeyboard), profile.controller)
        assertTrue("no touch controls", profile.controls.isEmpty())
    }

    @Test
    fun thePaddlesBuiltInHoldsTheDialAndItsFire() {
        assertEquals(
            listOf(ControlSettings.Dial, ControlSettings.DialFire),
            bundled.getValue("paddles-atari.json").second.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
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
