package com.rainbowdev.pocket.controls

import com.rainbowdev.pocket.core.OrbKeyboard
import com.rainbowdev.pocket.core.OrbModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInProfilesTest {
    private val full = OrbKeyboard.FULL
    private val small = OrbKeyboard.SMALL
    private val grand = OrbKeyboard.GRAND

    @Test
    fun eachFileIsListedOnlyForItsOwnMachine() {
        val bundled = listOf(
            full to game("game-lode", "Lode Runner"),
            small to game("game-lode-ii", "Lode Runner"),
            small to game("game-only-ii", "Orb Mark I Only")
        )

        assertEquals(listOf("game-lode"), BuiltInProfiles.forFamily(bundled, full).map { it.id })
        assertEquals(
            listOf("game-lode-ii", "game-only-ii"),
            BuiltInProfiles.forFamily(bundled, small).map { it.id }
        )
    }

    @Test
    fun builtInIdsAreRecognised() {
        assertTrue(BuiltInProfiles.isBuiltIn("game-lode"))
        assertFalse(BuiltInProfiles.isBuiltIn("8c1e-uuid"))
        assertFalse(BuiltInProfiles.isBuiltIn(null))
    }

    @Test
    fun builtInFileMustUseTheBuiltInIdPrefix() {
        val json = ProfileCodec.encodeExport(OrbModel.CATALOG.keyboards.profileFormat, full, game("not-builtin", "X")).toString()

        val result = runCatching { BuiltInProfiles.parse(json, OrbModel.CATALOG.keyboards) }

        assertTrue(result.isFailure)
    }

    private fun game(id: String, name: String) = CustomInputProfile(
        id = id,
        name = name,
        controls = listOf(key("left-space", "SPC"))
    )

    private fun key(id: String, action: String) = CustomControl(
        id = id,
        side = CustomSide.LEFT,
        bounds = LogicalBounds(1f, 1f, 4f, 3f),
        settings = ControlSettings.Key(action, text = action)
    )
}
