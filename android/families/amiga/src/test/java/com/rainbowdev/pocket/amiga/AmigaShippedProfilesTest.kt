package com.rainbowdev.pocket.amiga

import com.rainbowdev.pocket.controls.BuiltInProfiles
import com.rainbowdev.pocket.controls.ControlSettings
import com.rainbowdev.pocket.controls.ControllerMap
import com.rainbowdev.pocket.controls.CustomInputValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The built-in profiles the family ships for the Amiga's keyboard: they load, they're valid, and no ID is ever lost. */
class AmigaShippedProfilesTest {
    /**
     * Every built-in ID that has ever shipped. Bookmarks and the "profile in
     * use" setting store these, so one must never be renamed or removed.
     */
    private val shippedIds = setOf("game-controller-amiga", "game-joystick-amiga", "game-mouse-amiga", "game-ultima-iv-amiga")

    private val bundled = File("src/main/assets/${BuiltInProfiles.ASSET_DIRECTORY}")
        .listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
        .associate { it.name to BuiltInProfiles.parse(it.readText(), AmigaModel.CATALOG.keyboards) }

    @Test
    fun theGamepadBuiltInHoldsTheDefaultMap() {
        val (family, profile) = bundled.getValue("controller-amiga.json")
        assertEquals(AmigaKeyboard, family)
        assertEquals(AmigaKeyboard.gamepadProfileId, profile.id)
        assertEquals(ControllerMap.default(AmigaKeyboard), profile.controller)
        assertTrue("no touch controls", profile.controls.isEmpty())
    }

    @Test
    fun theMouseBuiltInHoldsTheTouchpadAndBothButtons() {
        assertEquals(
            listOf(ControlSettings.Touchpad(), ControlSettings.MouseButton(0), ControlSettings.MouseButton(1)),
            bundled.getValue("mouse-amiga.json").second.controls.map { it.settings }.filterNot { it is ControlSettings.Key }
        )
    }

    @Test
    fun everyShippedBuiltInIdStillExistsAndNoneIsUnlisted() {
        assertEquals(shippedIds, bundled.values.map { it.second.id }.toSet())
    }

    @Test
    fun everyBuiltInIsValidForTheAmigasKeyboard() {
        for ((name, loaded) in bundled) {
            val problems = CustomInputValidator.validate(loaded.second, loaded.first)
            assertTrue("$name: $problems", problems.isEmpty())
        }
    }
}
